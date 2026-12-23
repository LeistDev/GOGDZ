package io.github.leistdev.gogdz.data.source.gdzru

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.SourceId
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.model.flattenTasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GdzRuTaskParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/gdzru/$name")!!.readText(Charsets.UTF_8)

    private val textbook = Textbook(
        id = "gdzru:/class-5/matematika/vilenkin-shvacburd/",
        sourceId = SourceId("gdzru"),
        gradeNumber = 5,
        subjectTitle = "Математика",
        title = "Математика 5 класс",
        authors = emptyList(),
        year = null,
        editionLabel = null,
        bookType = null,
        part = null,
        publisher = null,
        series = null,
        coverUrl = null,
        url = "https://gdz.ru/class-5/matematika/vilenkin-shvacburd/",
    )

    @Test
    fun `parseTaskStructure builds nested sections and deduplicates tasks`() {
        val sections = GdzRuTaskParser.parseTaskStructure(fixture("book-structure.html"), textbook)

        assertEquals(listOf("Глава 1", "Глава 2"), sections.map { it.title })

        val chapter1 = sections[0]
        assertEquals(1, chapter1.sections.size)
        val theme = chapter1.sections[0]
        assertEquals("1. Натуральные числа", theme.title)
        assertEquals(listOf("Параграф 1", "Параграф 2"), theme.sections.map { it.title })
        assertEquals(listOf("1.1", "1.2"), theme.sections[0].tasks.map { it.label })
        assertEquals("1.3", theme.sections[1].tasks.single().label)

        val chapter2 = sections[1]
        assertTrue(chapter2.sections.isEmpty())
        assertEquals(listOf("2.1"), chapter2.tasks.map { it.label })
        assertEquals(
            "https://gdz.ru/class-5/matematika/vilenkin-shvacburd/2-1-item-1/",
            chapter2.tasks.single().url,
        )

        val flat = sections.flattenTasks()
        assertEquals(listOf("1.1", "1.2", "1.3", "2.1"), flat.map { it.label })
        assertEquals(4, flat.map { it.id }.toSet().size)
        assertEquals(
            "gdzru:/class-5/matematika/vilenkin-shvacburd/1-1-item-1/",
            flat.first().id,
        )
        // Пагинация не должна попадать в структуру.
        assertTrue(flat.none { it.label == "99.99" })
    }

    @Test
    fun `parseTaskStructure wraps flat task list into untitled section`() {
        val html = """
            <html><body><div class="task__list">
              <a class="task__button js-task-button" href="/class-5/matematika/vilenkin-shvacburd/1/" title="1">1</a>
              <a class="task__button js-task-button" href="/class-5/matematika/vilenkin-shvacburd/2/" title="2">2</a>
            </div></body></html>
        """.trimIndent()

        val sections = GdzRuTaskParser.parseTaskStructure(html, textbook)

        assertEquals(1, sections.size)
        assertNull(sections.single().title)
        assertEquals(listOf("1", "2"), sections.single().tasks.map { it.label })
    }

    @Test
    fun `parseTaskStructure throws ParseError without task container`() {
        assertThrows(SourceException.ParseError::class.java) {
            GdzRuTaskParser.parseTaskStructure("<html><body><p>Нет заданий</p></body></html>", textbook)
        }
    }

    @Test
    fun `parseTask extracts condition, classic solutions and trusted images`() {
        val url = "https://gdz.ru/class-5/matematika/vilenkin-shvacburd/1-1-item-1/"

        val task = GdzRuTaskParser.parseTask(fixture("task.html"), url, "1.1")

        assertEquals("gdzru:/class-5/matematika/vilenkin-shvacburd/1-1-item-1/", task.id)
        assertEquals("1.1", task.title)
        assertEquals(url, task.sourceUrl)
        assertEquals(
            "1.1 Прочитайте числа:\nа) 1000000;\nб) 15000000;\nв) 2000000.",
            task.condition,
        )

        assertEquals(
            listOf("Решебник 2026", "Решебник 2020", "Решебник 2021"),
            task.solutions.map { it.title },
        )

        val first = task.solutions[0]
        assertEquals(
            listOf(
                SolutionBlock.Image("https://gdz.ru/attachments/images/tasks/000/186/096/0000/2026.jpg"),
            ),
            first.blocks,
        )

        val textVariant = task.solutions[1]
        assertEquals(2, textVariant.blocks.size)
        assertEquals(
            SolutionBlock.Text("Ответ: 1000000, 15000000, 2000000."),
            textVariant.blocks[0],
        )
        assertEquals(
            SolutionBlock.Image("https://gdz.ru/attachments/images/tasks/000/186/096/0000/2020.jpg"),
            textVariant.blocks[1],
        )

        val last = task.solutions[2]
        assertEquals(
            listOf(
                SolutionBlock.Image("https://gdz.ru/attachments/images/tasks/000/186/096/0000/2021.jpg"),
            ),
            last.blocks,
        )

        val allImages = task.solutions.flatMap { it.blocks }.filterIsInstance<SolutionBlock.Image>().map { it.url }
        assertTrue(allImages.all { it.startsWith("https://gdz.ru/attachments/images/tasks/") })
        assertTrue(allImages.none { it.contains("ai.jpg") })
        assertTrue(allImages.none { it.contains("ads.example.com") })
        assertTrue(allImages.none { it.contains("evil.example.org") })
    }

    @Test
    fun `parseTask throws ParseError when condition is missing`() {
        assertThrows(SourceException.ParseError::class.java) {
            GdzRuTaskParser.parseTask(
                fixture("task-broken.html"),
                "https://gdz.ru/class-5/matematika/vilenkin-shvacburd/1-1-item-1/",
                "1.1",
            )
        }
    }

    @Test
    fun `parseTask allows missing condition when workbook has a classic solution`() {
        val url = "https://gdz.ru/class-1/muzyka/rabochaya-tetrad-kritskaya/4-s/"

        val task = GdzRuTaskParser.parseTask(fixture("workbook-task.html"), url, "4")

        assertEquals("", task.condition)
        assertEquals(listOf("Решебник"), task.solutions.map { it.title })
        assertEquals(
            listOf(SolutionBlock.Image("https://gdz.ru/attachments/images/tasks/000/110/905/0000/workbook.jpg")),
            task.solutions.single().blocks,
        )
        assertEquals("gdzru:/class-1/muzyka/rabochaya-tetrad-kritskaya/4-s/", task.id)
    }
}
