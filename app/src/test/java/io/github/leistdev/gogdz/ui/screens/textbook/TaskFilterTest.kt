package io.github.leistdev.gogdz.ui.screens.textbook

import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.flattenTasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskFilterTest {
    private fun task(label: String) = TaskSummary(
        id = "gdzru:/task/$label",
        label = label,
        url = "https://gdz.ru/task/$label",
    )

    private val sections = listOf(
        TaskSection(
            id = "chapter-1",
            title = "Глава 1",
            tasks = listOf(task("1.1"), task("1.2")),
            sections = listOf(
                TaskSection(
                    id = "p-1",
                    title = "§ 1",
                    tasks = listOf(task("1.10"), task("2.1")),
                    sections = listOf(
                        TaskSection(
                            id = "sub-1",
                            title = "Подраздел",
                            tasks = listOf(task("1.2.1")),
                        ),
                    ),
                ),
            ),
        ),
        TaskSection(
            id = "chapter-2",
            title = "Глава 2",
            tasks = listOf(task("3.1")),
        ),
    )

    @Test
    fun `blank query returns original sections`() {
        assertEquals(sections, filterTaskSections(sections, "   "))
    }

    @Test
    fun `filter matches labels case-insensitively and hides empty sections`() {
        val filtered = filterTaskSections(sections, "1.2")

        assertEquals(listOf("Глава 1"), filtered.map { it.title })
        val chapter = filtered.single()
        assertEquals(listOf("1.2"), chapter.tasks.map { it.label })
        val paragraph = chapter.sections.single()
        assertEquals("§ 1", paragraph.title)
        assertEquals(listOf("1.2.1"), paragraph.sections.single().tasks.map { it.label })
    }

    @Test
    fun `filter keeps only branches with matches`() {
        val filtered = filterTaskSections(sections, "2.1")
        val chapter = filtered.single()

        assertTrue(chapter.tasks.isEmpty())
        assertEquals(listOf("§ 1"), chapter.sections.map { it.title })
        assertEquals(listOf("2.1"), chapter.sections.single().tasks.map { it.label })
        assertTrue(chapter.sections.single().sections.isEmpty())
    }

    @Test
    fun `no matches produces empty list`() {
        assertTrue(filterTaskSections(sections, "99.99").isEmpty())
    }

    @Test
    fun `buildTextbookBlocks emits headers and two-column rows in order`() {
        val blocks = buildTextbookBlocks(sections)

        assertEquals(
            listOf(
                TextbookBlock.Header("chapter-1", "Глава 1", 0),
                TextbookBlock.TaskRow("chapter-1#0", listOf(task("1.1"), task("1.2"))),
                TextbookBlock.Header("p-1", "§ 1", 1),
                TextbookBlock.TaskRow("p-1#0", listOf(task("1.10"), task("2.1"))),
                TextbookBlock.Header("sub-1", "Подраздел", 2),
                TextbookBlock.TaskRow("sub-1#0", listOf(task("1.2.1"))),
                TextbookBlock.Header("chapter-2", "Глава 2", 0),
                TextbookBlock.TaskRow("chapter-2#0", listOf(task("3.1"))),
            ),
            blocks,
        )
    }

    @Test
    fun `flat structure has no headers and keeps source task order`() {
        val flat = listOf(
            TaskSection(
                id = "root",
                title = null,
                tasks = listOf(task("1"), task("2"), task("3")),
            ),
        )
        val blocks = buildTextbookBlocks(flat)

        assertEquals(
            listOf(
                TextbookBlock.TaskRow("root#0", listOf(task("1"), task("2"))),
                TextbookBlock.TaskRow("root#1", listOf(task("3"))),
            ),
            blocks,
        )
        assertEquals(3, flat.tasksCount())
        assertEquals(3, flat.flattenTasks().size)
    }
}
