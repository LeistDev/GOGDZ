package io.github.leistdev.gogdz.data

import io.github.leistdev.gogdz.data.source.gdzru.GdzRuUrls
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.SolutionVariant
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook

object TestData {
    val source = GdzRuUrls.SOURCE
    val grade5 = Grade("grade-5", 5, "5 класс")
    val subjectMath = Subject("matematika", "Математика")

    val textbook = Textbook(
        id = "gdzru:/class-5/matematika/vilenkin-shvacburd/",
        sourceId = source.id,
        gradeNumber = 5,
        subjectTitle = "Математика",
        title = "Математика 5 класс",
        authors = listOf("Виленкин Н.Я."),
        year = "2021-2026",
        editionLabel = "2021-2026",
        bookType = "Учебник",
        part = "1, 2",
        publisher = "Просвещение",
        series = null,
        coverUrl = null,
        url = "https://gdz.ru/class-5/matematika/vilenkin-shvacburd/",
    )

    val task1 = TaskSummary(
        id = "gdzru:/class-5/matematika/vilenkin-shvacburd/1-1-item-1/",
        label = "1.1",
        url = "https://gdz.ru/class-5/matematika/vilenkin-shvacburd/1-1-item-1/",
    )

    val task2 = TaskSummary(
        id = "gdzru:/class-5/matematika/vilenkin-shvacburd/1-1-item-2/",
        label = "1.2",
        url = "https://gdz.ru/class-5/matematika/vilenkin-shvacburd/1-1-item-2/",
    )

    val structure = listOf(
        TaskSection(
            id = "section-1",
            title = "Глава 1",
            tasks = listOf(task1, task2),
        ),
    )

    fun offlineDetail(
        task: TaskSummary = task1,
        primaryTitle: String = "Решебник 2026",
        primaryImage: String = "file:///data/offline/2026.jpg",
        onlineOnlyTitles: List<String> = emptyList(),
    ): TaskDetail = TaskDetail(
        id = task.id,
        title = task.label,
        condition = "Условие задания ${task.label}",
        solutions = listOf(
            SolutionVariant(
                id = "${task.id}#v0",
                title = primaryTitle,
                blocks = listOf(SolutionBlock.Image(primaryImage)),
            ),
        ),
        sourceUrl = task.url,
        onlineOnlyVariantTitles = onlineOnlyTitles,
    )

    fun detail(
        task: TaskSummary = task1,
        imageUrl: String = "https://gdz.ru/attachments/images/tasks/000/1.jpg",
        extraTitle: String? = null,
    ): TaskDetail {
        val primary = SolutionVariant(
            id = "${task.id}#v0",
            title = "Решебник 2026",
            blocks = listOf(SolutionBlock.Image(imageUrl)),
        )
        val solutions = buildList {
            add(primary)
            if (extraTitle != null) {
                add(
                    SolutionVariant(
                        id = "${task.id}#v1",
                        title = extraTitle,
                        blocks = listOf(SolutionBlock.Image("https://gdz.ru/attachments/images/tasks/000/2.jpg")),
                    ),
                )
            }
        }
        return TaskDetail(
            id = task.id,
            title = task.label,
            condition = "Условие задания ${task.label}",
            solutions = solutions,
            sourceUrl = task.url,
        )
    }
}
