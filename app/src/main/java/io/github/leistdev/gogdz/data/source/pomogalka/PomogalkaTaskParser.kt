package io.github.leistdev.gogdz.data.source.pomogalka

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

object PomogalkaTaskParser {
    private val variantNumberRegex = Regex("Вариант\\s*#?\\s*(\\d+)", RegexOption.IGNORE_CASE)
    private val conditionLabelRegex = Regex("^Задание\\s*/\\s*условие[^:]*:\\s*", RegexOption.IGNORE_CASE)

    fun parseTaskStructure(html: String, textbook: Textbook): List<TaskSection> {
        val doc = Jsoup.parse(html, textbook.url)
        val bookPath = PomogalkaUrls.path(textbook.url)
            ?: throw SourceException.ParseError("Некорректный адрес учебника")
        val bookPrefix = bookPath.trimEnd('/') + "/"
        val baseId = textbook.id
        val seen = mutableSetOf<String>()

        fun parseLink(link: Element): TaskSummary? {
            val rawHref = link.attr("href")
            val url = PomogalkaUrls.taskUrl(rawHref) ?: return null
            val path = PomogalkaUrls.path(url) ?: return null
            if (!path.startsWith(bookPrefix)) return null
            val id = PomogalkaUrls.taskId(url) ?: return null
            if (!seen.add(id)) return null
            val label = SourceText.cleanInline(link.text())
                .ifEmpty { SourceText.cleanInline(link.attr("title")) }
            if (label.isEmpty()) return null
            return TaskSummary(id = id, label = label, url = url)
        }

        val items = doc.select(".section-acc .acc__item")
        if (items.isEmpty()) {
            val hasList = doc.selectFirst(".task__list") != null
            val hasSection = doc.selectFirst(".section-acc") != null
            if (!hasList && !hasSection) {
                throw SourceException.ParseError("Не удалось найти список заданий")
            }
            val fallback = doc.select(".task__list a[href]").mapNotNull(::parseLink)
            return if (fallback.isNotEmpty()) {
                listOf(TaskSection(id = "$baseId#root", title = null, tasks = fallback))
            } else {
                emptyList()
            }
        }

        val result = mutableListOf<TaskSection>()
        for ((index, item) in items.withIndex()) {
            val opener = item.children().firstOrNull { it.hasClass("acc__item__opener") }
            val rawTitle = SourceText.cleanInline(opener?.selectFirst(".acc__title")?.text())
            val rawPart = SourceText.cleanInline(opener?.selectFirst(".books__title__number")?.text())
            val partLabel = Regex("\\d+").find(rawPart)?.value?.let { "Часть $it" }
            val title = listOfNotNull(partLabel, rawTitle.ifEmpty { null })
                .joinToString(" — ")
                .ifEmpty { null }
            val links = item.select(".task__list a[href]").ifEmpty { item.select("a[href]") }
            val tasks = links.mapNotNull(::parseLink)
            if (tasks.isNotEmpty()) {
                result += TaskSection(
                    id = "$baseId#s$index",
                    title = title,
                    tasks = tasks,
                )
            }
        }
        if (result.isEmpty()) {
            val fallback = doc.select(".task__list a[href]").mapNotNull(::parseLink)
            if (fallback.isNotEmpty()) {
                return listOf(TaskSection(id = "$baseId#root", title = null, tasks = fallback))
            }
        }
        return result
    }

    fun parseTask(html: String, sourceUrl: String, title: String): TaskDetail {
        val canonicalUrl = PomogalkaUrls.taskUrl(sourceUrl)
            ?: throw SourceException.ParseError("Некорректный адрес задания")
        val taskId = PomogalkaUrls.taskId(canonicalUrl)
            ?: throw SourceException.ParseError("Некорректный адрес задания")
        val doc = Jsoup.parse(html, canonicalUrl)
        val condition = parseCondition(doc)
        val solutions = parseSolutions(doc, taskId)
        val hasMarkup = doc.selectFirst(
            ".task-desc, .task-txt, .tabs-content.tasks-answer, .tasks-answer, .task-example-image",
        ) != null

        if (condition.isEmpty() && solutions.isEmpty() && !hasMarkup) {
            throw SourceException.ParseError("Не удалось разобрать страницу задания")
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
        val desc = doc.selectFirst(".task-desc")
        if (desc != null) {
            val clone = desc.clone()
            clone.select("script, style, noscript").remove()
            clone.select("strong").forEach { strong ->
                val text = SourceText.cleanInline(strong.text()).lowercase()
                if (text.startsWith("краткое условие") || text == "условие:") strong.remove()
            }
            val text = SourceText.extractWithLineBreaks(clone)
                .removePrefix("Краткое условие:").trim()
            if (text.isNotEmpty()) return text
        }
        val firstTab = doc.selectFirst(".tabs-content.tasks-answer")
        val conditionBlock = firstTab?.selectFirst(".task-text") ?: return ""
        val clone = conditionBlock.clone()
        clone.select("script, style, noscript").remove()
        clone.select("b").forEach { bold ->
            val text = SourceText.cleanInline(bold.text()).lowercase()
            if (text.startsWith("задание") || text.startsWith("условие")) bold.remove()
        }
        val text = SourceText.extractWithLineBreaks(clone)
        return conditionLabelRegex.replace(text, "").trim()
    }

    private fun parseSolutions(doc: Document, taskId: String): List<SolutionVariant> {
        val variants = mutableListOf<SolutionVariant>()
        val tabBlocks = doc.select(".tabs-content.tasks-answer")
        if (tabBlocks.isNotEmpty()) {
            for ((index, block) in tabBlocks.withIndex()) {
                val rawTitle = SourceText.cleanInline(block.selectFirst(".task-text")?.text())
                val variantTitle = variantTitle(rawTitle, index)
                val clone = block.clone()
                clone.select(
                    "script, style, noscript, iframe, .task-text, .pom-ab16-mid, .nerban, " +
                        "[id^=yandex_rtb], .bold",
                ).remove()
                val blocks = extractBlocks(clone)
                if (blocks.isNotEmpty()) {
                    variants += SolutionVariant(
                        id = "$taskId#v${variants.size}",
                        title = variantTitle,
                        blocks = blocks,
                    )
                }
            }
            if (variants.isNotEmpty()) return variants
        }

        val taskTxt = doc.selectFirst(".task-txt")
        if (taskTxt != null) {
            val clone = taskTxt.clone()
            clone.select("script, style, noscript, iframe, .nerban, [id^=yandex_rtb]").remove()
            val blocks = extractBlocks(clone)
            if (blocks.isNotEmpty()) {
                variants += SolutionVariant(
                    id = "$taskId#v0",
                    title = "Решение",
                    blocks = blocks,
                )
            }
            return variants
        }

        val examples = doc.select(".task-example-image")
        if (examples.isNotEmpty()) {
            val blocks = examples.flatMap { extractBlocks(it) }
            if (blocks.isNotEmpty()) {
                variants += SolutionVariant(
                    id = "$taskId#v0",
                    title = "Решение",
                    blocks = blocks,
                )
            }
        }
        return variants
    }

    private fun variantTitle(rawTitle: String, index: Int): String {
        val number = variantNumberRegex.find(rawTitle)?.groupValues?.getOrNull(1)
        if (number != null) return "Вариант #$number"
        return if (index == 0) "Решение" else "Решение #${index + 1}"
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
                is Element -> when (node.normalName()) {
                    "br" -> text.append('\n')
                    "script", "style", "noscript", "svg", "iframe" -> Unit
                    "img" -> {
                        val raw = node.attr("src").ifBlank { node.attr("data-src") }
                        val url = PomogalkaUrls.assetUrl(raw)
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
