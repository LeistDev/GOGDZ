package io.github.leistdev.gogdz.data.source.euroki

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

object EurokiTaskParser {
    fun parseTaskStructure(html: String, textbook: Textbook): List<TaskSection> {
        val doc = Jsoup.parse(html, textbook.url)
        val bookPath = EurokiUrls.path(textbook.url)
            ?: throw SourceException.ParseError("Некорректный адрес учебника")
        val bookPrefix = bookPath.trimEnd('/') + "/"
        val seen = mutableSetOf<String>()

        fun parseLink(link: Element): TaskSummary? {
            val url = EurokiUrls.taskUrl(link.attr("href")) ?: return null
            val path = EurokiUrls.path(url) ?: return null
            if (!path.startsWith(bookPrefix)) return null
            val id = EurokiUrls.taskId(url) ?: return null
            if (!seen.add(id)) return null
            val label = SourceText.cleanInline(link.text())
                .ifEmpty { SourceText.cleanInline(link.attr("title")) }
            if (label.isEmpty()) return null
            return TaskSummary(id = id, label = label, url = url)
        }

        val root = doc.selectFirst(".book-navigation__panel.gdz_view")
            ?: doc.selectFirst(".book-navigation__body .content_body")
            ?: doc.selectFirst(".book-navigation__body")
            ?: doc.selectFirst(".book-navigation")
            ?: throw SourceException.ParseError("Не удалось найти оглавление учебника")
        val baseId = textbook.id
        val result = mutableListOf<TaskSection>()
        var rootTasks = mutableListOf<TaskSummary>()

        fun flushRoot() {
            if (rootTasks.isNotEmpty()) {
                result += TaskSection(
                    id = "$baseId#root${result.size}",
                    title = null,
                    tasks = rootTasks.toList(),
                )
                rootTasks = mutableListOf()
            }
        }

        fun parseTopic(topic: Element, id: String): TaskSection? {
            val titleEl = topic.children().firstOrNull { it.hasClass("topic_headline") }
            val title = SourceText.cleanInline(titleEl?.text()).ifEmpty { null }
            val body = topic.children().firstOrNull { it.hasClass("topic_gdzs") } ?: topic
            val tasks = mutableListOf<TaskSummary>()
            val children = mutableListOf<TaskSection>()

            fun visit(container: Element) {
                for (child in container.children()) {
                    when {
                        child.normalName() == "a" -> parseLink(child)?.let { tasks += it }
                        child.hasClass("book-navigation__topic") ||
                            child.hasClass("outul") ||
                            child.hasClass("inul") -> {
                            parseTopic(child, "$id-${children.size}")?.let { children += it }
                        }
                        else -> visit(child)
                    }
                }
            }
            visit(body)
            if (title == null && tasks.isEmpty() && children.isEmpty()) return null
            return TaskSection(id = id, title = title, sections = children, tasks = tasks)
        }

        fun parseTaskList(ul: Element, id: String): Pair<List<TaskSummary>, List<TaskSection>> {
            val tasks = mutableListOf<TaskSummary>()
            val sections = mutableListOf<TaskSection>()
            for (li in ul.children().filter { it.normalName() == "li" }) {
                val directLink = li.children().firstOrNull { it.normalName() == "a" }
                    ?: li.selectFirst("a[href]")
                val parsed = directLink?.let(::parseLink)
                if (parsed != null) tasks += parsed
                for (nested in li.children().filter { it.normalName() == "ul" }) {
                    val (nestedTasks, nestedSections) = parseTaskList(nested, "$id-n${sections.size}")
                    val title = SourceText.cleanInline(directLink?.text()).ifEmpty { null }
                    if (nestedTasks.isNotEmpty() || nestedSections.isNotEmpty()) {
                        sections += TaskSection(
                            id = "$id-s${sections.size}",
                            title = title,
                            sections = nestedSections,
                            tasks = nestedTasks,
                        )
                    }
                }
            }
            return tasks to sections
        }

        fun visitRoot(container: Element) {
            for (child in container.children()) {
                when {
                    child.hasClass("book-navigation__topic") ||
                        child.hasClass("outul") ||
                        child.hasClass("inul") -> {
                        flushRoot()
                        parseTopic(child, "$baseId#t${result.size}")?.let { result += it }
                    }
                    child.normalName() == "ul" && child.hasClass("book-navigation__list") -> {
                        val (tasks, sections) = parseTaskList(child, "$baseId#l${result.size}")
                        rootTasks += tasks
                        if (sections.isNotEmpty()) {
                            flushRoot()
                            result += sections
                        }
                    }
                    child.normalName() == "a" -> {
                        parseLink(child)?.let { rootTasks += it }
                    }
                    else -> visitRoot(child)
                }
            }
        }

        visitRoot(root)
        flushRoot()

        if (result.isEmpty()) {
            val fallback = root.select("a[href]").mapNotNull(::parseLink)
            if (fallback.isNotEmpty()) {
                return listOf(TaskSection(id = "$baseId#root", title = null, tasks = fallback))
            }
        }
        return result
    }

    fun parseTask(html: String, sourceUrl: String, title: String): TaskDetail {
        val canonicalUrl = EurokiUrls.taskUrl(sourceUrl)
            ?: throw SourceException.ParseError("Некорректный адрес задания")
        val taskId = EurokiUrls.taskId(canonicalUrl)
            ?: throw SourceException.ParseError("Некорректный адрес задания")
        val doc = Jsoup.parse(html, canonicalUrl)
        val condition = parseCondition(doc)
        val variants = parseSolutions(doc, taskId)
        val hasSolutionMarkup = doc.selectFirst(
            ".gdz-edition-panel, .gdz-photo-card, .gdz-solution-card, .gdz-editions",
        ) != null

        if (condition.isEmpty() && variants.isEmpty() && !hasSolutionMarkup) {
            throw SourceException.ParseError("Не удалось разобрать страницу задания")
        }

        return TaskDetail(
            id = taskId,
            title = title,
            condition = condition,
            solutions = variants,
            sourceUrl = canonicalUrl,
        )
    }

    private fun parseCondition(doc: Document): String {
        val element = doc.selectFirst(".gdz-task-condition, .task__condition, .gdz-condition, .task-condition")
            ?: return ""
        val clone = element.clone()
        clone.select("script, style, noscript, .gdz-photo-link, button").remove()
        return SourceText.extractWithLineBreaks(clone)
    }

    private fun parseSolutions(doc: Document, taskId: String): List<SolutionVariant> {
        val variants = mutableListOf<SolutionVariant>()

        val panels = doc.select(".gdz-edition-panel")
        if (panels.isNotEmpty()) {
            val tabs = doc.select(".gdz-editions__tab")
            for ((index, panel) in panels.withIndex()) {
                val panelId = panel.id()
                val tab = tabs.firstOrNull { it.attr("aria-controls") == panelId }
                val rawName = SourceText.cleanInline(tab?.selectFirst(".gdz-editions__name")?.text())
                val variantTitle = if (panels.size <= 1) {
                    "Решение"
                } else {
                    rawName.ifEmpty { "Издание №${index + 1}" }
                }
                val answers = panel.select(".gdz-solution-card__answer")
                    .ifEmpty { panel.select(".gdz-solution-card") }
                val blocks = answers.flatMap { extractAnswerBlocks(it) }
                if (blocks.isNotEmpty()) {
                    variants += SolutionVariant(
                        id = "$taskId#v${variants.size}",
                        title = variantTitle,
                        blocks = blocks,
                    )
                }
            }
        }

        if (variants.isEmpty()) {
            val photoCards = doc.select(".gdz-photo-card")
            if (photoCards.isNotEmpty()) {
                variants += parsePhotoSolutions(photoCards, taskId)
            }
        }

        if (variants.isEmpty()) {
            val cards = doc.select(".gdz-solution-card")
            if (cards.isNotEmpty()) {
                val blocks = cards.flatMap { extractAnswerBlocks(it) }
                if (blocks.isNotEmpty()) {
                    variants += SolutionVariant(
                        id = "$taskId#v0",
                        title = "Решение",
                        blocks = blocks,
                    )
                }
            }
        }
        return variants
    }

    private fun parsePhotoSolutions(photoCards: List<Element>, taskId: String): List<SolutionVariant> {
        val groups = mutableListOf<PhotoGroup>()
        var current: PhotoGroup? = null

        fun currentGroup(title: String?): PhotoGroup {
            val group = current
            if (group != null) return group
            val created = PhotoGroup(title)
            groups += created
            current = created
            return created
        }

        for (card in photoCards) {
            for (child in card.children()) {
                if (child.hasClass("custom_title")) {
                    val title = SourceText.cleanInline(child.text()).ifEmpty { null }
                    current = PhotoGroup(title).also { groups += it }
                    continue
                }
                val imageContainers = when {
                    child.hasClass("gdz_img") -> listOf(child)
                    else -> child.select(".gdz_img").toList()
                }
                for (container in imageContainers) {
                    val group = currentGroup(current?.title)
                    for (img in container.select("img")) {
                        val raw = img.attr("src").ifBlank { img.attr("data-src") }
                        EurokiUrls.solutionImageUrl(raw)?.let { group.blocks += SolutionBlock.Image(it) }
                    }
                }
            }
        }

        val nonEmpty = groups.filter { it.blocks.isNotEmpty() }
        return nonEmpty.mapIndexed { index, group ->
            val title = when {
                nonEmpty.size == 1 -> "Решение"
                else -> group.title?.ifEmpty { null } ?: "Издание №${index + 1}"
            }
            SolutionVariant(
                id = "$taskId#v$index",
                title = title,
                blocks = group.blocks,
            )
        }
    }

    private data class PhotoGroup(
        val title: String?,
        val blocks: MutableList<SolutionBlock> = mutableListOf(),
    )

    private fun extractAnswerBlocks(answer: Element): List<SolutionBlock> {
        val clone = answer.clone()
        clone.select(
            "script, style, noscript, iframe, aside, .gdz-photo-link, .task-share, button, " +
                ".ai-card, .ai-standalone, .gdz-solution-card__badge, .gdz-solution-card__header, " +
                "[id^=yandex_rtb], .empty_place, .nerban",
        ).remove()

        for (math in clone.select("span.math, .tex-reserve").toList()) {
            val raw = math.text()
            if (raw.contains("Еуроки") || raw.contains("без мороки")) {
                val removable = math.parents().firstOrNull { it.normalName() == "p" }
                    ?.takeIf { it !== clone }
                    ?: math
                removable.remove()
            } else {
                val plain = EurokiText.latexToPlain(raw)
                math.empty()
                math.appendText(plain)
            }
        }
        return extractBlocks(clone)
    }

    private fun extractBlocks(element: Element): List<SolutionBlock> {
        val blocks = mutableListOf<SolutionBlock>()
        val text = StringBuilder()

        fun flushText() {
            val raw = text.toString()
            val normalized = SourceText.normalizeLines(raw).let { clean ->
                if (clean.contains("\\[") || clean.contains("\\text{") || clean.contains("\\frac{")) {
                    EurokiText.latexToPlain(clean)
                } else {
                    clean
                }
            }
            if (normalized.isNotEmpty()) blocks += SolutionBlock.Text(normalized)
            text.clear()
        }

        fun visit(node: Node) {
            when (node) {
                is TextNode -> text.append(node.wholeText.replace('\u00A0', ' '))
                is Element -> when (node.normalName()) {
                    "br" -> text.append('\n')
                    "script", "style", "noscript", "svg", "iframe" -> Unit
                    "img" -> {
                        val raw = node.attr("src").ifBlank { node.attr("data-src") }
                        val url = EurokiUrls.solutionImageUrl(raw)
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
                else -> Unit
            }
        }
        visit(element)
        flushText()
        return blocks
    }
}
