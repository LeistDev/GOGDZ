package io.github.leistdev.gogdz.data.source.reshak

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceText
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.SolutionVariant
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

object ReshakTaskParser {
    private val introRegex = Regex(
        "^(Рассмотрим\\s+вариант\\s+решения\\s+задания|Привед[её]м\\s+выдержку\\s+из\\s+задания|Задание\\s+из\\s+учебника)",
        RegexOption.IGNORE_CASE,
    )
    private val solutionHeadingRegex = Regex("^Решение(\\s*#\\s*\\d*)?", RegexOption.IGNORE_CASE)

    fun parseTaskStructure(html: String, textbook: Textbook): List<TaskSection> {
        val doc = Jsoup.parse(html, textbook.url)
        val baseId = textbook.id
        val seen = mutableSetOf<String>()

        fun parseLink(link: Element): TaskSummary? {
            val url = ReshakUrls.taskUrl(link.attr("href")) ?: return null
            val id = ReshakUrls.taskId(url) ?: return null
            if (!seen.add(id)) return null
            val label = SourceText.cleanInline(link.text())
                .ifEmpty { SourceText.cleanInline(link.attr("title")) }
            if (label.isEmpty()) return null
            return TaskSummary(id = id, label = label, url = url)
        }

        val menu = doc.selectFirst("#extremum-slide-menu-index") ?: doc.selectFirst("#slidemenu")
        if (menu != null && menu.select("a[href]").any { ReshakUrls.taskUrl(it.attr("href")) != null }) {
            val sections = parseMenu(menu, baseId, ::parseLink)
            if (sections.isNotEmpty()) return sections
        }

        val article = doc.selectFirst("article.lcol")
        if (article != null) {
            val result = mutableListOf<TaskSection>()
            val rootTasks = mutableListOf<TaskSummary>()
            val pendingTitles = mutableListOf<String>()
            var currentTitle: String? = null
            var currentTasks = mutableListOf<TaskSummary>()

            fun flushCurrent() {
                if (currentTasks.isNotEmpty()) {
                    result += TaskSection(
                        id = "$baseId#s${result.size}",
                        title = currentTitle,
                        tasks = currentTasks.toList(),
                    )
                    currentTasks = mutableListOf()
                }
                currentTitle = null
            }

            fun flushRoot() {
                if (rootTasks.isNotEmpty()) {
                    result += TaskSection(
                        id = "$baseId#r${result.size}",
                        title = null,
                        tasks = rootTasks.toList(),
                    )
                    rootTasks.clear()
                }
            }

            for (child in article.children()) {
                when {
                    child.normalName() == "br" -> {
                        flushCurrent()
                        pendingTitles.clear()
                    }
                    child.hasClass("subtitle") -> {
                        flushCurrent()
                        flushRoot()
                        val title = SourceText.cleanInline(child.text())
                        if (title.isNotEmpty()) pendingTitles += title
                    }
                    child.hasClass("razdel") -> {
                        val tasks = child.select("a[href]").mapNotNull(::parseLink)
                        if (tasks.isEmpty()) continue
                        if (pendingTitles.isNotEmpty()) {
                            flushCurrent()
                            flushRoot()
                            currentTitle = pendingTitles.joinToString(" ")
                            pendingTitles.clear()
                            currentTasks += tasks
                        } else if (currentTitle != null) {
                            currentTasks += tasks
                        } else {
                            rootTasks += tasks
                        }
                    }
                }
            }
            flushCurrent()
            flushRoot()

            if (result.isNotEmpty()) return result

            val allLinks = article.select("a[href]")
                .mapNotNull(::parseLink)
            if (allLinks.isNotEmpty()) {
                return listOf(TaskSection(id = "$baseId#root", title = null, tasks = allLinks))
            }
            throw SourceException.ParseError("Не найден список заданий")
        }
        throw SourceException.ParseError("Не найден список заданий")
    }

    private fun parseMenu(
        menu: Element,
        baseId: String,
        parseLink: (Element) -> TaskSummary?,
    ): List<TaskSection> {
        val rootTasks = mutableListOf<TaskSummary>()
        val topSections = mutableListOf<SectionBuilder>()
        var currentTop: SectionBuilder? = null
        var currentSub: SectionBuilder? = null

        for (el in menu.allElements) {
            val classes = el.classNames()
            when {
                classes.contains("sublnk") || classes.contains("extremum-click") -> {
                    val title = SourceText.cleanInline(el.text())
                    if (title.isNotEmpty() && el.children().none { it.hasClass("partName") }) {
                        val section = SectionBuilder(
                            id = "$baseId#m${topSections.size}",
                            title = title,
                        )
                        topSections += section
                        currentTop = section
                        currentSub = null
                    }
                }
                classes.contains("partName") -> {
                    val title = SourceText.cleanInline(el.text())
                    if (title.isNotEmpty()) {
                        val sub = SectionBuilder(
                            id = "${currentTop?.id ?: "$baseId#m${topSections.size}"}#p${currentTop?.children?.size ?: 0}",
                            title = title,
                        )
                        val parent = currentTop
                        if (parent != null) {
                            parent.children += sub
                        } else {
                            topSections += sub
                        }
                        currentSub = sub
                    }
                }
                el.normalName() == "a" -> {
                    val task = parseLink(el) ?: continue
                    val target = currentSub ?: currentTop
                    if (target != null) target.tasks += task else rootTasks += task
                }
            }
        }

        val result = mutableListOf<TaskSection>()
        if (rootTasks.isNotEmpty()) {
            result += TaskSection(id = "$baseId#root", title = null, tasks = rootTasks)
        }
        result += topSections.map { it.build() }
        return result
    }

    fun parseTask(html: String, sourceUrl: String, title: String): TaskDetail {
        val canonicalUrl = ReshakUrls.taskUrl(sourceUrl)
            ?: throw SourceException.ParseError("Некорректный адрес задания")
        val taskId = ReshakUrls.taskId(canonicalUrl)
            ?: throw SourceException.ParseError("Некорректный адрес задания")
        val doc = Jsoup.parse(html, canonicalUrl)
        val condition = parseCondition(doc)
        val solutions = parseSolutions(doc, taskId)

        if (condition.isEmpty() && solutions.isEmpty()) {
            throw SourceException.ParseError("Не найдено условие или решение задания")
        }

        return TaskDetail(
            id = taskId,
            title = title,
            condition = condition,
            solutions = solutions,
            sourceUrl = canonicalUrl,
        )
    }

    private fun parseCondition(doc: Document): String {
        val container = doc.selectFirst("#txt_otvet .text_zad")
            ?: doc.selectFirst(".text_zad")
            ?: return ""
        val clone = container.clone()
        clone.select("script, style, noscript, noindex, .text-zad-note").remove()
        clone.select("div").forEach { div ->
            if (div.children().isEmpty()) {
                val text = SourceText.cleanInline(div.text())
                if (text.startsWith("*") || introRegex.containsMatchIn(text)) {
                    div.remove()
                }
            }
        }
        return SourceText.extractWithLineBreaks(clone)
    }

    private fun parseSolutions(doc: Document, taskId: String): List<SolutionVariant> {
        val variants = mutableListOf<SolutionVariant>()
        val article = doc.selectFirst("article.lcol") ?: doc.body()
        var currentTitle: String? = null
        var currentBlocks = mutableListOf<SolutionBlock>()
        var collecting = false

        fun flushTitle() {
            if (collecting) {
                val blocks = currentBlocks.toList()
                if (blocks.isNotEmpty()) {
                    variants += SolutionVariant(
                        id = "$taskId#v${variants.size}",
                        title = currentTitle ?: "Решение",
                        blocks = blocks,
                    )
                }
            }
            collecting = false
            currentTitle = null
            currentBlocks = mutableListOf()
        }

        for (child in article.children()) {
            if (isSolutionTitle(child)) {
                flushTitle()
                if (isAiElement(child)) continue
                currentTitle = SourceText.cleanInline(child.text()).ifEmpty { "Решение" }
                collecting = true
                continue
            }
            if (!collecting) continue
            if (child.hasClass("text_zad")) continue
            when {
                child.id() == "txt_otvet" -> {
                    currentBlocks += collectPicImages(child)
                }
                isAiElement(child) -> Unit
                child.classNames().any { it.contains("pic_otvet") } -> {
                    currentBlocks += collectPicImages(child)
                }
                child.hasClass("mainInfo") -> {
                    currentBlocks += extractMainInfoBlocks(child, skipSolutionHeadings = false)
                }
            }
        }
        flushTitle()

        if (variants.isNotEmpty()) return variants

        val groups = collectUntitledPicGroups(doc)
        if (groups.isNotEmpty()) {
            return groups.mapIndexed { index, blocks ->
                SolutionVariant(
                    id = "$taskId#v$index",
                    title = if (groups.size > 1) "Решение #${index + 1}" else "Решение",
                    blocks = blocks,
                )
            }
        }

        val mainBlocks = doc.select(".mainInfo")
            .filter { !isAiElement(it) }
            .flatMap { extractMainInfoBlocks(it, skipSolutionHeadings = true) }
        if (mainBlocks.isNotEmpty()) {
            return listOf(
                SolutionVariant(
                    id = "$taskId#v0",
                    title = "Решение",
                    blocks = mainBlocks,
                ),
            )
        }
        return emptyList()
    }

    private fun collectUntitledPicGroups(doc: Document): List<List<SolutionBlock>> {
        val first = mutableListOf<SolutionBlock>()
        val second = mutableListOf<SolutionBlock>()
        for (div in doc.select("[class*=pic_otvet]")) {
            if (isAiElement(div)) continue
            val classes = div.classNames()
            val isSecond = classes.any { it == "pic_otvet2" || it.startsWith("pic_otvet2_") }
            val isFirst = !isSecond && classes.any {
                it == "pic_otvet" || it == "pic_otvet1" || it.startsWith("pic_otvet1_")
            }
            if (!isFirst && !isSecond) continue
            val images = collectPicImages(div)
            if (images.isEmpty()) continue
            (if (isSecond) second else first) += images
        }
        return listOf(first, second).filter { it.isNotEmpty() }
    }

    private fun collectPicImages(container: Element): List<SolutionBlock> {
        val blocks = mutableListOf<SolutionBlock>()
        for (img in container.select("img")) {
            val raw = img.attr("src").ifBlank { img.attr("data-src") }
            ReshakUrls.assetUrl(raw)?.let { blocks += SolutionBlock.Image(it) }
        }
        return blocks
    }

    private fun extractMainInfoBlocks(
        mainInfo: Element,
        skipSolutionHeadings: Boolean,
    ): List<SolutionBlock> {
        val clone = mainInfo.clone()
        clone.select(
            "script, style, noscript, iframe, .videos, .video-container, .taskVideo, " +
                ".ai-card, .ai-standalone, .ai-analysis, .ai-solution-title, " +
                "[id^=yandex_rtb], .empty_place, .nerban, button, .presentation-block",
        ).remove()

        val root = clone.clone()
        if (skipSolutionHeadings) {
            val firstHeading = clone.children().firstOrNull { el ->
                el.normalName() == "h2" && solutionHeadingRegex.containsMatchIn(SourceText.cleanInline(el.text()))
            }
            if (firstHeading != null) {
                val filtered = Element("div")
                var afterHeading = false
                for (node in clone.childNodes()) {
                    if (!afterHeading) {
                        if (node === firstHeading) afterHeading = true
                        continue
                    }
                    filtered.appendChild(node.clone())
                }
                filtered.select("h2.titleh2").remove()
                return extractBlocks(filtered)
            }
            root.select("h2.titleh2").remove()
            return extractBlocks(root)
        }
        return extractBlocks(root)
    }

    private fun extractBlocks(element: Element): List<SolutionBlock> {
        val blocks = mutableListOf<SolutionBlock>()
        val text = StringBuilder()

        fun flushText() {
            val normalized = SourceText.normalizeLines(text.toString())
            if (normalized.isNotEmpty()) blocks += SolutionBlock.Text(normalized)
            text.clear()
        }

        fun visit(node: Node) {
            when (node) {
                is TextNode -> text.append(node.wholeText.replace('\u00A0', ' '))
                is Element -> {
                    if (isAiElement(node)) return
                    when (node.normalName()) {
                        "br" -> text.append('\n')
                        "script", "style", "noscript", "svg", "iframe" -> Unit
                        "img" -> {
                            val raw = node.attr("src").ifBlank { node.attr("data-src") }
                            val url = ReshakUrls.assetUrl(raw)
                            if (url != null) {
                                flushText()
                                if (blocks.lastOrNull() != SolutionBlock.Image(url)) {
                                    blocks += SolutionBlock.Image(url)
                                }
                            }
                        }
                        "p", "div", "li", "tr", "section", "article",
                        "blockquote", "h1", "h2", "h3", "h4", "h5", "h6",
                        -> {
                            text.append('\n')
                            node.childNodes().forEach(::visit)
                            text.append('\n')
                        }
                        "td", "th" -> {
                            node.childNodes().forEach(::visit)
                            text.append(' ')
                        }
                        else -> node.childNodes().forEach(::visit)
                    }
                }
                else -> Unit
            }
        }
        visit(element)
        flushText()
        return blocks
    }

    private fun isSolutionTitle(el: Element): Boolean =
        el.hasClass("solution-title") || el.selectFirst(".solution-title") != null

    private fun isAiElement(el: Element): Boolean =
        el.hasClass("ai-standalone") ||
            el.hasClass("ai-analysis--solution") ||
            el.hasClass("ai-analysis") ||
            el.hasClass("ai-solution-title")

    private class SectionBuilder(
        val id: String,
        val title: String?,
        val tasks: MutableList<TaskSummary> = mutableListOf(),
        val children: MutableList<SectionBuilder> = mutableListOf(),
    ) {
        fun build(): TaskSection = TaskSection(
            id = id,
            title = title,
            sections = children.map { it.build() },
            tasks = tasks,
        )
    }
}
