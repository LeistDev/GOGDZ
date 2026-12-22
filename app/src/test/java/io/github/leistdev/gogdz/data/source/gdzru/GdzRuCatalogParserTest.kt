package io.github.leistdev.gogdz.data.source.gdzru

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GdzRuCatalogParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/gdzru/$name")!!.readText(Charsets.UTF_8)

    @Test
    fun `parseGrades finds grades 1-11 from catalog`() {
        val grades = GdzRuCatalogParser.parseGrades(fixture("home.html"))

        assertEquals((1..11).toList(), grades.map { it.number })
        assertEquals("1 класс", grades.first().title)
        assertEquals("11 класс", grades.last().title)
        assertEquals("grade-5", grades[4].id)
    }

    @Test
    fun `parseGrades throws ParseError on empty markup`() {
        assertThrows(SourceException.ParseError::class.java) {
            GdzRuCatalogParser.parseGrades("<html><body></body></html>")
        }
    }

    @Test
    fun `parseSubjects keeps only subjects of current grade`() {
        val grade = Grade("grade-5", 5, "5 класс")

        val subjects = GdzRuCatalogParser.parseSubjects(fixture("class5.html"), grade)

        assertEquals(listOf("matematika", "russkii_yazik", "english"), subjects.map { it.id })
        assertEquals(listOf("Математика", "Русский язык", "Английский язык"), subjects.map { it.title })
    }

    @Test
    fun `parseSubjects throws ParseError when no subjects found`() {
        val grade = Grade("grade-5", 5, "5 класс")
        assertThrows(SourceException.ParseError::class.java) {
            GdzRuCatalogParser.parseSubjects("<html><body><a class=\"link-sub\" href=\"/class-4/matematika/\">Математика</a></body></html>", grade)
        }
    }

    @Test
    fun `parseTextbooks extracts metadata, cover and stable ids`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")

        val books = GdzRuCatalogParser.parseTextbooks(fixture("subject5-math.html"), grade, subject)

        assertEquals(2, books.size)

        val first = books[0]
        assertEquals("gdzru:/class-5/matematika/vilenkin-shvacburd/", first.id)
        assertEquals("gdzru", first.sourceId.value)
        assertEquals(5, first.gradeNumber)
        assertEquals("Математика", first.subjectTitle)
        assertEquals("Математика 5 класс", first.title)
        assertEquals(listOf("Виленкин Н.Я.", "Жохов В.И.", "Чесноков А.С."), first.authors)
        assertEquals("2021-2026", first.year)
        assertEquals("2021-2026", first.editionLabel)
        assertEquals("Учебник", first.bookType)
        assertEquals("1, 2", first.part)
        assertEquals("Просвещение", first.publisher)
        assertNull(first.series)
        assertEquals(
            "https://gdz.ru/attachments/images/covers/000/186/096/0000/alt-matematika-5-class-vilenkin.jpg",
            first.coverUrl,
        )
        assertEquals("https://gdz.ru/class-5/matematika/vilenkin-shvacburd/", first.url)

        val second = books[1]
        assertEquals("gdzru:/class-5/matematika/vilenkin/", second.id)
        assertEquals(listOf("Н.Я. Виленкин", "В.И. Жохов"), second.authors)
        assertEquals("2017-2019", second.year)
        assertEquals("Школа России", second.series)
        assertEquals("Просвещение", second.publisher)
        assertNull(second.bookType)
        assertNull(second.part)
        assertEquals(
            "https://gdz.ru/attachments/images/covers/000/005/818/0000/matematika-5-klass-vilenkin.jpg",
            second.coverUrl,
        )
    }

    @Test
    fun `parseTextbooks returns empty list for empty book list`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")
        val books = GdzRuCatalogParser.parseTextbooks(
            "<html><body><div class=\"book__list\"></div></body></html>",
            grade,
            subject,
        )
        assertTrue(books.isEmpty())
    }

    @Test
    fun `parseTextbooks throws ParseError when list markup is missing`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")
        assertThrows(SourceException.ParseError::class.java) {
            GdzRuCatalogParser.parseTextbooks("<html><body><p>Пусто</p></body></html>", grade, subject)
        }
    }
}
