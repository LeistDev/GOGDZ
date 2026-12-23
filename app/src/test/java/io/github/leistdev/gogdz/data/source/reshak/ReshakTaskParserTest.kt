package io.github.leistdev.gogdz.data.source.reshak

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

class ReshakTaskParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/reshak/$name")!!.readText(Charsets.UTF_8)

    private val textbook = Textbook(
        id = "reshak:/reshebniki/algebra/7/mordkovich/index.html",
        sourceId = SourceId("reshak"),
        gradeNumber = 7,
        subjectTitle = "Алгебра",
        title = "Мордкович",
        authors = emptyList(),
        year = null,
        editionLabel = null,
        bookType = null,
        part = null,
        publisher = null,
        series = null,
        coverUrl = null,
        url = "https://reshak.ru/reshebniki/algebra/7/mordkovich/index.html",
    )

    @Test
    fun `parseTaskStructure groups flat razdel lists by subtitles and deduplicates`() {
        val sections = ReshakTaskParser.parseTaskStructure(fixture("book.html"), textbook)

        assertEquals(listOf(null, "Часть 1", "Домашняя контрольная работа №1: Вариант 1:", "Вариант 2:"), sections.map { it.title })

        val flat = sections.flattenTasks()
        assertEquals(listOf("1.1", "1.2", "2.1", "ДКР 1.1", "ДКР 1.2"), flat.map { it.label })
        assertEquals(5, flat.map { it.id }.toSet().size)
        assertEquals(
            "reshak:/otvet/reshebniki.php?otvet=1&predmet=mord7",
            flat.last().id,
        )
        assertTrue(flat.none { it.url.contains("/search/") })
        assertTrue(flat.none { it.url.contains("/reshebniki/algebra/7/other/") })
    }

    @Test
    fun `parseTaskStructure builds module and part sections from slider menu`() {
        val sections = ReshakTaskParser.parseTaskStructure(fixture("book-modules.html"), textbook)

        assertEquals(listOf("Модуль 1", "Модуль 2"), sections.map { it.title })
        val module1 = sections[0]
        assertEquals(listOf("Часть 1a", "Часть 1b"), module1.sections.map { it.title })
        assertEquals(listOf("1", "2"), module1.sections[0].tasks.map { it.label })
        assertEquals(listOf("1"), module1.sections[1].tasks.map { it.label })
        assertEquals(
            "https://reshak.ru/otvet/otvet_txt.php?otvet1=/spotlight5/images/module1/a/1",
            module1.sections[0].tasks.first().url,
        )
        assertEquals(
            "reshak:/otvet/otvet_txt.php?otvet1=/spotlight5/images/module1/a/1",
            module1.sections[0].tasks.first().id,
        )
        // Дубликат ссылки в «Модуле 2» не попадает дважды.
        assertEquals(1, sections[1].sections.single().tasks.size)
    }

    @Test
    fun `parseTaskStructure throws ParseError without task markup`() {
        assertThrows(SourceException.ParseError::class.java) {
            ReshakTaskParser.parseTaskStructure("<html><body><p>Нет заданий</p></body></html>", textbook)
        }
    }

    @Test
    fun `parseTask extracts condition and image solutions while skipping AI`() {
        val url = "https://reshak.ru/otvet/mord7.php?otvet1=1-1"

        val task = ReshakTaskParser.parseTask(fixture("task-image.html"), url, "1.1")

        assertEquals("reshak:/otvet/mord7.php?otvet1=1-1", task.id)
        assertEquals(url, task.sourceUrl)
        assertEquals("1.1", task.title)
        assertEquals(
            "Прочитайте текст.\nЧто нового о значении языка вы узнали?\nОбъясните ответ.",
            task.condition,
        )
        assertEquals(
            listOf("Решение #1(Учебник 2026)", "Решение #3(Учебник 2019)"),
            task.solutions.map { it.title },
        )
        assertEquals(
            listOf(
                SolutionBlock.Image("https://reshak.ru/reshebniki/russkijazik/5/ladizhenskaya/images1/2023/1.png"),
            ),
            task.solutions[0].blocks,
        )
        assertEquals(
            listOf(
                SolutionBlock.Image("https://reshak.ru/reshebniki/russkijazik/5/ladizhenskaya/images1/2019/1.png"),
            ),
            task.solutions[1].blocks,
        )
        val text = task.solutions.flatMap { it.blocks }.filterIsInstance<SolutionBlock.Text>()
        assertTrue(text.none { it.text.contains("нейросет") })
        assertTrue(task.solutions.flatMap { it.blocks }.filterIsInstance<SolutionBlock.Image>().none { it.url.contains("ads.example.com") })
    }

    @Test
    fun `parseTask collects additional images of the single workbook solution`() {
        val url = "https://reshak.ru/otvet/reshebniki.php?otvet=1&predmet=vilenkin_rt5"

        val task = ReshakTaskParser.parseTask(fixture("task-workbook.html"), url, "1")

        assertEquals("", task.condition)
        assertEquals(listOf("Решение"), task.solutions.map { it.title })
        assertEquals(
            listOf(
                SolutionBlock.Image("https://reshak.ru/reshebniki/matematika/5/vilenkin_rt/images1/1.png"),
                SolutionBlock.Image("https://reshak.ru/reshebniki/matematika/5/vilenkin_rt/images1/1-.png"),
                SolutionBlock.Image("https://reshak.ru/reshebniki/matematika/5/vilenkin_rt/images1/1--.png"),
            ),
            task.solutions.single().blocks,
        )
    }

    @Test
    fun `parseTask combines text solutions and strips intro and AI`() {
        val url = "https://reshak.ru/otvet/otvet_txt.php?otvet1=/spotlight5/images/module1/a/1"

        val task = ReshakTaskParser.parseTask(fixture("task-text.html"), url, "1")

        assertEquals(
            "Модуль 1\nSchool days\n1 a) Listen and repeat.",
            task.condition,
        )
        assertEquals(listOf("Решение"), task.solutions.map { it.title })
        val blocks = task.solutions.single().blocks
        assertEquals(2, blocks.size)
        val text = (blocks[0] as SolutionBlock.Text).text
        assertTrue(text.contains("English – Английский язык"))
        assertTrue(text.contains("Art"))
        assertTrue(text.contains("b) Расположите слова в алфавитном порядке."))
        assertTrue(!text.contains("Решение #"))
        assertTrue(!text.contains("нейросет"))
        assertEquals(
            SolutionBlock.Image("https://reshak.ru/reshebniki/english/5/spotlight/images/module1/a/1.png"),
            blocks[1],
        )
    }

    @Test
    fun `parseTask supports text solutions with inline images and hidden condition`() {
        val url = "https://reshak.ru/otvet/reshebniki.php?otvet=1&predmet=vigasin_new5"

        val task = ReshakTaskParser.parseTask(fixture("task-text-image.html"), url, "Параграф 1")

        assertEquals("", task.condition)
        assertEquals(listOf("Решение"), task.solutions.map { it.title })
        val blocks = task.solutions.single().blocks
        assertEquals(5, blocks.size)
        assertEquals("§1. Древнейшие люди", (blocks[0] as SolutionBlock.Text).text)
        assertEquals(
            SolutionBlock.Image("https://reshak.ru/reshebniki/istoria/5/vigasin_new/jsonImages/1-1.png"),
            blocks[1],
        )
        assertTrue((blocks[2] as SolutionBlock.Text).text.contains("Археолог — учёный"))
        assertEquals(
            SolutionBlock.Image("https://reshak.ru/reshebniki/istoria/5/vigasin_new/jsonImages/1-2.png"),
            blocks[3],
        )
        assertEquals("Область находится в Африке.", (blocks[4] as SolutionBlock.Text).text)
    }

    @Test
    fun `parseTask throws ParseError for broken page`() {
        assertThrows(SourceException.ParseError::class.java) {
            ReshakTaskParser.parseTask(
                fixture("task-broken.html"),
                "https://reshak.ru/otvet/mord7.php?otvet1=1-1",
                "1.1",
            )
        }
    }
}
