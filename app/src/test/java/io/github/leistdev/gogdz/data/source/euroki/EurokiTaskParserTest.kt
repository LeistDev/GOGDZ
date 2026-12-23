package io.github.leistdev.gogdz.data.source.euroki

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

class EurokiTaskParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/euroki/$name")!!.readText(Charsets.UTF_8)

    private fun textbook(url: String) = Textbook(
        id = "euroki:" + EurokiUrls.path(url),
        sourceId = SourceId("euroki"),
        gradeNumber = 5,
        subjectTitle = "Математика",
        title = "Книга",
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
    fun `parseTaskStructure reads flat navigation list and deduplicates`() {
        val bookUrl = "https://www.euroki.org/gdz/ru/matematika/5_klass/reshebnik-409"

        val sections = EurokiTaskParser.parseTaskStructure(fixture("book-flat.html"), textbook(bookUrl))

        assertEquals(1, sections.size)
        assertNull(sections.single().title)
        val tasks = sections.single().tasks
        assertEquals(listOf("Стр. 10", "Стр. 11"), tasks.map { it.label })
        assertEquals(
            "euroki:/gdz/ru/matematika/5_klass/reshebnik-409/str-10",
            tasks.first().id,
        )
        assertEquals(
            "https://www.euroki.org/gdz/ru/matematika/5_klass/reshebnik-409/str-10",
            tasks.first().url,
        )
        assertTrue(tasks.none { it.url.contains("other-book") })
        assertTrue(tasks.none { it.url.contains("/search") })
    }

    @Test
    fun `parseTaskStructure builds topics with nested parts and root tasks in order`() {
        val bookUrl = "https://www.euroki.org/gdz/ru/russkiy/5_klass/ladyzhenskaya-520"

        val sections = EurokiTaskParser.parseTaskStructure(fixture("book-topics.html"), textbook(bookUrl))

        assertEquals(listOf("Контрольные вопросы и задания", "Развитие речи", null), sections.map { it.title })

        val first = sections[0]
        assertEquals(listOf("Часть 1:", "Часть 2:"), first.sections.map { it.title })
        assertEquals(listOf("Вопрос (стр. 7)", "Вопрос (стр. 10)"), first.sections[0].tasks.map { it.label })
        assertEquals(listOf("Вопрос (стр. 11)"), first.sections[1].tasks.map { it.label })

        assertEquals(listOf("Развитие речи (стр. 35)"), sections[1].tasks.map { it.label })
        assertEquals(listOf("1", "2"), sections[2].tasks.map { it.label })

        val flat = sections.flattenTasks()
        assertEquals(
            listOf("Вопрос (стр. 7)", "Вопрос (стр. 10)", "Вопрос (стр. 11)", "Развитие речи (стр. 35)", "1", "2"),
            flat.map { it.label },
        )
        assertEquals(6, flat.map { it.id }.toSet().size)
    }

    @Test
    fun `parseTaskStructure throws ParseError without navigation markup`() {
        val bookUrl = "https://www.euroki.org/gdz/ru/matematika/5_klass/reshebnik-409"
        assertThrows(SourceException.ParseError::class.java) {
            EurokiTaskParser.parseTaskStructure("<html><body><p>Нет оглавления</p></body></html>", textbook(bookUrl))
        }
    }

    @Test
    fun `parseTask extracts text editions, converts LaTeX and skips watermark and ads`() {
        val taskUrl = "https://www.euroki.org/gdz/ru/algebra/7_klass/reshebnik-merzlyak-polonskii-yakir-89/zadanie-1"

        val task = EurokiTaskParser.parseTask(fixture("task-text.html"), taskUrl, "1")

        assertEquals("euroki:/gdz/ru/algebra/7_klass/reshebnik-merzlyak-polonskii-yakir-89/zadanie-1", task.id)
        assertEquals(taskUrl, task.sourceUrl)
        assertEquals("", task.condition)
        assertEquals(listOf("Издание №1", "Издание №2"), task.solutions.map { it.title })

        val first = task.solutions[0].blocks
        assertEquals(3, first.size)
        assertEquals(SolutionBlock.Text("1) 0,72 + 3,018 = 3,738"), first[0])
        assertEquals(
            SolutionBlock.Image("https://www.euroki.org/system/books/txt_images/book_16989293060763202/image2.png"),
            first[1],
        )
        assertEquals(
            SolutionBlock.Text("4) 5,4 :6 = 54 :60 = 54/60 =\n5) 4 7/10 = 4,7"),
            first[2],
        )

        val second = task.solutions[1].blocks
        assertEquals(1, second.size)
        assertEquals(SolutionBlock.Text("1) 4 7/10 = 4,7\n2) 9/100 = 0,09"), second[0])

        val allText = task.solutions.flatMap { it.blocks }.filterIsInstance<SolutionBlock.Text>().joinToString("\n") { it.text }
        assertTrue(!allText.contains("Еуроки"))
        assertTrue(!allText.contains("без мороки"))
        assertTrue(!allText.contains("ГДЗ по фото"))
        val allImages = task.solutions.flatMap { it.blocks }.filterIsInstance<SolutionBlock.Image>().map { it.url }
        assertTrue(allImages.none { it.contains("ads.example.com") })
    }

    @Test
    fun `parseTask extracts photo editions and skips empty or foreign images`() {
        val taskUrl = "https://www.euroki.org/gdz/ru/russkiy/5_klass/ladyzhenskaya-fgos-2023-520/zadanie-1"

        val task = EurokiTaskParser.parseTask(fixture("task-photo.html"), taskUrl, "1")

        assertEquals("", task.condition)
        assertEquals(listOf("Новое издание", "Новое издание №3"), task.solutions.map { it.title })
        assertEquals(
            listOf(
                SolutionBlock.Image("https://imgs.euroki.org/books/gdzs/10774/3062623.png?v=1736767405"),
            ),
            task.solutions[0].blocks,
        )
        assertEquals(
            listOf(
                SolutionBlock.Image("https://imgs.euroki.org/books/gdzs/3852/2608109.png"),
            ),
            task.solutions[1].blocks,
        )
    }

    @Test
    fun `parseTask returns empty solutions when page only says no variant`() {
        val taskUrl = "https://www.euroki.org/gdz/ru/russkiy/5_klass/ladyzhenskaya-fgos-2023-520/kontrolnye-voprosy-i-zadaniya-chast-1-zadanie-vopros-str-10"

        val task = EurokiTaskParser.parseTask(fixture("task-no-solution.html"), taskUrl, "Вопрос (стр. 10)")

        assertEquals("", task.condition)
        assertTrue(task.solutions.isEmpty())
        assertEquals(
            "euroki:/gdz/ru/russkiy/5_klass/ladyzhenskaya-fgos-2023-520/kontrolnye-voprosy-i-zadaniya-chast-1-zadanie-vopros-str-10",
            task.id,
        )
    }

    @Test
    fun `parseTask throws ParseError for broken page`() {
        val taskUrl = "https://www.euroki.org/gdz/ru/russkiy/5_klass/ladyzhenskaya-fgos-2023-520/zadanie-1"
        assertThrows(SourceException.ParseError::class.java) {
            EurokiTaskParser.parseTask(fixture("task-broken.html"), taskUrl, "1")
        }
    }
}
