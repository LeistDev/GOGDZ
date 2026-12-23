package io.github.leistdev.gogdz.data.source.pomogalka

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.SourceId
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.model.flattenTasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PomogalkaTaskParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/pomogalka/$name")!!.readText(Charsets.UTF_8)

    private fun textbook(url: String) = Textbook(
        id = "pomogalka:" + PomogalkaUrls.path(url),
        sourceId = SourceId("pomogalka"),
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
        url = url,
    )

    @Test
    fun `parseTaskStructure reads parts and skips duplicates and foreign links`() {
        val bookUrl = "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/"

        val sections = PomogalkaTaskParser.parseTaskStructure(fixture("book.html"), textbook(bookUrl))

        assertEquals(listOf("Часть 1 — Номера с 1.1 по 4.182", "Вопросы к параграфам"), sections.map { it.title })
        val flat = sections.flattenTasks()
        assertEquals(listOf("стр. 9 Вопросы к §1.1", "1.1", "Вопрос 1"), flat.map { it.label })
        assertEquals(3, flat.map { it.id }.toSet().size)
        assertEquals(
            "pomogalka:/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/",
            flat[1].id,
        )
        assertEquals(
            "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/",
            flat[1].url,
        )
        assertTrue(flat.none { it.url.contains("6-klass") })
    }

    @Test
    fun `parseTaskStructure throws ParseError without task markup`() {
        val bookUrl = "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/"
        assertThrows(SourceException.ParseError::class.java) {
            PomogalkaTaskParser.parseTaskStructure("<html><body><p>Нет заданий</p></body></html>", textbook(bookUrl))
        }
    }

    @Test
    fun `parseTask extracts short condition and solution image ignoring forbidden paths`() {
        val taskUrl = "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/"

        val task = PomogalkaTaskParser.parseTask(fixture("task-image.html"), taskUrl, "1.1")

        assertEquals(
            "pomogalka:/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/",
            task.id,
        )
        assertEquals(taskUrl, task.sourceUrl)
        assertEquals(
            "По таблице о домашних животных ответьте: а) что в 7-й строке; б) каких животных нет.",
            task.condition,
        )
        assertEquals(listOf("Решение"), task.solutions.map { it.title })
        assertEquals(
            listOf(
                SolutionBlock.Image("https://pomogalka.me/img/5-klass-vilenkin-prosveshchenie-2023/1-1.png"),
            ),
            task.solutions.single().blocks,
        )
    }

    @Test
    fun `parseTask extracts tab condition, text solution and image variants`() {
        val taskUrl = "https://pomogalka.me/5-klass/russkij-yazyk/ladyzhenskaya-baranov/uprazhnenie-1/"

        val task = PomogalkaTaskParser.parseTask(fixture("task-tabs.html"), taskUrl, "Упражнение 1")

        assertEquals(
            "Прочитайте высказывание Н. Карамзина. Как автор характеризует богатство русского языка?",
            task.condition,
        )
        assertEquals(
            listOf("Решение", "Вариант #2", "Вариант #3"),
            task.solutions.map { it.title },
        )

        val first = task.solutions[0].blocks
        assertEquals(1, first.size)
        val text = (first[0] as SolutionBlock.Text).text
        assertTrue(text.contains("В чем заключается богатство русского языка?"))
        assertTrue(text.contains("Н. Карамзин характеризует богатство языка как что-то гордое и величественное."))
        assertTrue(text.contains("Какие слова так звучат?"))
        assertTrue(text.contains("Шумит, гремит"))

        assertEquals(
            listOf(SolutionBlock.Image("https://pomogalka.me/img/5-klass-ladyzhenskaya-2020/1.png")),
            task.solutions[1].blocks,
        )
        assertEquals(
            listOf(SolutionBlock.Image("https://pomogalka.me/img/5-klass-ladyzhenskaya/1.png")),
            task.solutions[2].blocks,
        )
        val images = task.solutions.flatMap { it.blocks }.filterIsInstance<SolutionBlock.Image>().map { it.url }
        assertTrue(images.none { it.contains("img-res") })
    }

    @Test
    fun `parseTask throws ParseError for broken page`() {
        val taskUrl = "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/"
        assertThrows(SourceException.ParseError::class.java) {
            PomogalkaTaskParser.parseTask(fixture("task-broken.html"), taskUrl, "1.1")
        }
    }

    @Test
    fun `parseTask keeps condition without solution as valid page`() {
        val taskUrl = "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/nomer-1-1/"
        val html = """<html><body><div class="task-desc"><strong>Краткое условие:</strong> Вычислите 2+2.</div></body></html>"""

        val task = PomogalkaTaskParser.parseTask(html, taskUrl, "1.1")

        assertEquals("Вычислите 2+2.", task.condition)
        assertTrue(task.solutions.isEmpty())
    }
}
