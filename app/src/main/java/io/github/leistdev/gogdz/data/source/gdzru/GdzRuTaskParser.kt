package io.github.leistdev.gogdz.data.source.gdzru

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.SolutionVariant
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object GdzRuTaskParser {
    private val excludedFigureSelectors = listOf(
        "iframe",
        ".video-container",
        ".videos",
        ".taskVideo",
        ".ai-card",
    )

    fun parseTaskStructure(html: String, textbook: Textbook): List<TaskSection> {
        val doc = Jsoup.parse(html, textbook.url)
        val root = doc.selectFirst(".task__list")
            ?: throw SourceException.ParseError("Не найден список заданий")
        val seenPaths = mutableSetOf<String>()
        val baseId = textbook.id

        fun parseTaskLink(link: Element): TaskSummary? {
            val path = GdzRuUrls.path(link.attr("href")) ?: return null
            if (!seenPaths.add(path)) return null
            val label = GdzRuText.cleanInline(link.attr("title"))
                .ifEmpty { GdzRuText.cleanInline(link.text()) }
            if (label.isEmpty()) return null
            return TaskSummary(
                id = GdzRuUrls.taskId(path),
                label = label,
                url = GdzRuUrls.pageUrl(path),
            )
        }

        fun parseSectionElement(element: Element, sectionId: String): TaskSection {
            val title = element.children()
                .firstOrNull { child ->
                    child.normalName() in setOf("h1", "h2", "h3", "h4", "h5", "h6") || child.hasClass("heading")
                }
                ?.let { GdzRuText.cleanInline(it.text()) }
                ?.takeIf { it.isNotEmpty() }
            val tasks = mutableListOf<TaskSummary>()
            val nested = mutableListOf<TaskSection>()

            fun visit(container: Element) {
                for (child in container.children()) {
                    val name = child.normalName()
                    when {
                        name == "section" && child.hasClass("section-task") -> {
                            nested += parseSectionElement(child, "$sectionId-${nested.size}")
                        }
                        name == "a" && child.hasClass("task__button") -> {
                            parseTaskLink(child)?.let { tasks += it }
                        }
                        child.hasClass("task-search") || child.hasClass("tasks-pagination") -> Unit
                        else -> visit(child)
                    }
                }
            }
            visit(element)
            return TaskSection(id = sectionId, title = title, sections = nested, tasks = tasks)
        }

        val rootTasks = mutableListOf<TaskSummary>()
        val rootSections = mutableListOf<TaskSection>()

        fun visitRoot(container: Element) {
            for (child in container.children()) {
                val name = child.normalName()
                when {
                    name == "section" && child.hasClass("section-task") -> {
                        rootSections += parseSectionElement(child, "$baseId#s${rootSections.size}")
                    }
                    name == "a" && child.hasClass("task__button") -> {
                        parseTaskLink(child)?.let { rootTasks += it }
                    }
                    child.hasClass("task-search") || child.hasClass("tasks-pagination") -> Unit
                    else -> visitRoot(child)
                }
            }
        }
        visitRoot(root)

        if (rootSections.isEmpty() && rootTasks.isEmpty()) return emptyList()
        val result = mutableListOf<TaskSection>()
        if (rootTasks.isNotEmpty()) {
            result += TaskSection(id = "$baseId#root", title = null, tasks = rootTasks)
        }
        result += rootSections
        return result
    }

    fun parseTask(html: String, sourceUrl: String, title: String): TaskDetail {
        val doc = Jsoup.parse(html, sourceUrl)
        val conditionElement = doc.selectFirst(".solution-card_condition .task__condition")
            ?: doc.selectFirst(".task__condition")
        val condition = conditionElement?.let { GdzRuText.extractWithLineBreaks(it) }.orEmpty()
        val path = GdzRuUrls.path(sourceUrl)
            ?: throw SourceException.ParseError("Некорректный адрес задания")
        val taskId = GdzRuUrls.taskId(path)

        val solutions = mutableListOf<SolutionVariant>()
        for (figure in doc.select("figure.task-container")) {
            val editionTitle = GdzRuText.cleanInline(figure.attr("data-edition-title"))
            if (editionTitle.isEmpty()) continue
            if (isExcludedVariant(figure, editionTitle)) continue
            val card = figure.selectFirst(".solution-card") ?: continue
            val blocks = extractBlocks(card)
            if (blocks.isEmpty()) continue
            solutions += SolutionVariant(
                id = "$taskId#v${solutions.size}",
                title = editionTitle,
                blocks = blocks,
            )
        }

        // У части рабочих тетрадей на источнике нет условия — только решение.
        // Битая разметка определяется по отсутствию и условия, и классических решений.
        if (conditionElement == null && solutions.isEmpty()) {
            throw SourceException.ParseError("Не найдено условие задания")
        }

        return TaskDetail(
            id = taskId,
            title = title,
            condition = condition,
            solutions = solutions,
            sourceUrl = GdzRuUrls.pageUrl(path),
        )
    }

    private fun isExcludedVariant(figure: Element, editionTitle: String): Boolean {
        val lower = editionTitle.lowercase()
        if (lower.startsWith("ии") || lower.contains("ии-решебник") || lower.contains("нейро")) return true
        if (lower.contains("видеореш")) return true
        if (excludedFigureSelectors.any { figure.selectFirst(it) != null }) return true
        return false
    }

    private fun extractBlocks(card: Element): List<SolutionBlock> {
        val clone = card.clone()
        clone.select(
            "figcaption, .task__buttons, .task__photo-promo, .overtask, button, script, style, " +
                "noscript, iframe, .videos, .video-container, .taskVideo, .ai-card, .edition-end",
        ).remove()

        val imageUrls = LinkedHashSet<String>()
        for (img in clone.select("img")) {
            val raw = img.attr("src").ifBlank { img.attr("data-src") }
            GdzRuUrls.taskImageUrl(raw)?.let { imageUrls += it }
        }
        clone.select(".task-img-container").remove()
        val text = GdzRuText.extractWithLineBreaks(clone)

        val blocks = mutableListOf<SolutionBlock>()
        if (text.isNotBlank()) blocks += SolutionBlock.Text(text)
        for (url in imageUrls) blocks += SolutionBlock.Image(url)
        return blocks
    }
}
