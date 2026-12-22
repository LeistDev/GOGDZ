package io.github.leistdev.gogdz.domain.model

import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class SourceId(val value: String)

@Serializable
data class Source(
    val id: SourceId,
    val displayName: String,
    val domain: String,
    val baseUrl: String,
)

@Serializable
data class Grade(
    val id: String,
    val number: Int,
    val title: String,
)

@Serializable
data class Subject(
    val id: String,
    val title: String,
)

@Serializable
data class Textbook(
    val id: String,
    val sourceId: SourceId,
    val gradeNumber: Int,
    val subjectTitle: String,
    val title: String,
    val authors: List<String>,
    val year: String?,
    val editionLabel: String?,
    val bookType: String?,
    val part: String?,
    val publisher: String?,
    val series: String?,
    val coverUrl: String?,
    val url: String,
)

@Serializable
data class TaskSection(
    val id: String,
    val title: String?,
    val sections: List<TaskSection> = emptyList(),
    val tasks: List<TaskSummary> = emptyList(),
)

@Serializable
data class TaskSummary(
    val id: String,
    val label: String,
    val url: String,
)

@Serializable
data class TaskDetail(
    val id: String,
    val title: String,
    val condition: String,
    val solutions: List<SolutionVariant>,
    val sourceUrl: String,
    /**
     * Названия дополнительных изданий, которые есть на источнике, но не сохранены офлайн.
     * Показываются в переключателе, чтобы объяснить, что вариант доступен только онлайн.
     */
    val onlineOnlyVariantTitles: List<String> = emptyList(),
) {
    val primarySolution: SolutionVariant? get() = solutions.firstOrNull()
}

@Serializable
data class SolutionVariant(
    val id: String,
    val title: String,
    val blocks: List<SolutionBlock>,
)

@Serializable
sealed interface SolutionBlock {
    @Serializable
    data class Text(val text: String) : SolutionBlock

    @Serializable
    data class Image(val url: String) : SolutionBlock
}

fun List<TaskSection>.flattenTasks(): List<TaskSummary> {
    val result = mutableListOf<TaskSummary>()
    fun visit(section: TaskSection) {
        result += section.tasks
        section.sections.forEach(::visit)
    }
    forEach(::visit)
    return result
}
