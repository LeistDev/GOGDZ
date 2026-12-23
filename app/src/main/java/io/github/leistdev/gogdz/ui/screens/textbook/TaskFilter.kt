package io.github.leistdev.gogdz.ui.screens.textbook

import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary

sealed interface TextbookBlock {
    val key: String

    data class Header(
        val id: String,
        val title: String,
        val level: Int,
    ) : TextbookBlock {
        override val key: String get() = "h:$id"
    }

    data class TaskRow(
        val id: String,
        val tasks: List<TaskSummary>,
    ) : TextbookBlock {
        override val key: String get() = "r:$id"
    }
}

/**
 * Сопоставление метки задания с запросом. Чисто цифровой запрос ищется как подстрока,
 * а запрос с точками/буквами — только с границы номера, чтобы «2.1» не находил «1.2.1».
 */
internal fun taskLabelMatches(label: String, query: String): Boolean {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return true
    if (trimmed.all { it.isDigit() }) return label.contains(trimmed, ignoreCase = true)
    var start = 0
    while (start <= label.length - trimmed.length) {
        val index = label.indexOf(trimmed, start, ignoreCase = true)
        if (index < 0) return false
        val previous = label.getOrNull(index - 1)
        if (previous == null || (!previous.isDigit() && previous != '.')) return true
        start = index + 1
    }
    return false
}

/** Фильтр по номеру задания: пустые разделы и подразделы скрываются. */
fun filterTaskSections(sections: List<TaskSection>, query: String): List<TaskSection> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return sections

    fun filterSection(section: TaskSection): TaskSection? {
        val matchingTasks = section.tasks.filter { taskLabelMatches(it.label, trimmed) }
        val matchingSubsections = section.sections.mapNotNull(::filterSection)
        return if (matchingTasks.isEmpty() && matchingSubsections.isEmpty()) {
            null
        } else {
            section.copy(tasks = matchingTasks, sections = matchingSubsections)
        }
    }
    return sections.mapNotNull(::filterSection)
}

fun buildTextbookBlocks(sections: List<TaskSection>): List<TextbookBlock> {
    val blocks = mutableListOf<TextbookBlock>()
    fun visit(section: TaskSection, level: Int) {
        section.title?.takeIf { it.isNotBlank() }?.let {
            blocks += TextbookBlock.Header(id = section.id, title = it, level = level)
        }
        section.tasks.chunked(2).forEachIndexed { index, chunk ->
            blocks += TextbookBlock.TaskRow(id = "${section.id}#$index", tasks = chunk)
        }
        section.sections.forEach { visit(it, level + 1) }
    }
    sections.forEach { visit(it, 0) }
    return blocks
}

/** Считает задания рекурсивно, без создания промежуточного плоского списка. */
fun List<TaskSection>.tasksCount(): Int {
    var count = 0
    fun visit(section: TaskSection) {
        count += section.tasks.size
        section.sections.forEach(::visit)
    }
    forEach(::visit)
    return count
}
