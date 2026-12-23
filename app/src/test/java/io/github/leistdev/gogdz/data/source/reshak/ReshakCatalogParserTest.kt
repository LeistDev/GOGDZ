package io.github.leistdev.gogdz.data.source.reshak

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReshakCatalogParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/reshak/$name")!!.readText(Charsets.UTF_8)

    @Test
    fun `parseGrades finds available grades from nav`() {
        val grades = ReshakCatalogParser.parseGrades(fixture("home.html"))

        assertEquals(listOf(3, 5, 11), grades.map { it.number })
        assertEquals(listOf("grade-3", "grade-5", "grade-11"), grades.map { it.id })
        assertEquals("5 класс", grades[1].title)
    }

    @Test
    fun `parseGrades throws ParseError on empty markup`() {
        assertThrows(SourceException.ParseError::class.java) {
            ReshakCatalogParser.parseGrades("<html><body></body></html>")
        }
    }

    @Test
    fun `parseSubjects keeps only subjects of current grade`() {
        val grade = Grade("grade-5", 5, "5 класс")

        val subjects = ReshakCatalogParser.parseSubjects(fixture("tag5.html"), grade)

        assertEquals(listOf("math", "rus", "eng"), subjects.map { it.id })
        assertEquals(listOf("Математика", "Русский", "Английский"), subjects.map { it.title })
    }

    @Test
    fun `parseSubjects throws ParseError when no subjects found`() {
        val grade = Grade("grade-7", 7, "7 класс")
        assertThrows(SourceException.ParseError::class.java) {
            ReshakCatalogParser.parseSubjects(fixture("tag5.html"), grade)
        }
    }

    @Test
    fun `parseTextbooks extracts metadata, cover and stable ids`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("math", "Математика")

        val books = ReshakCatalogParser.parseTextbooks(fixture("tag5-math.html"), grade, subject)

        assertEquals(3, books.size)

        val first = books[0]
        assertEquals("reshak:/reshebniki/matematika/5/vilenkin_prosv/index.html", first.id)
        assertEquals("reshak", first.sourceId.value)
        assertEquals(5, first.gradeNumber)
        assertEquals("Математика", first.subjectTitle)
        assertEquals("Виленкин", first.title)
        assertEquals(listOf("Виленкин", "Жохов", "Александрова"), first.authors)
        assertEquals("2025,2020", first.year)
        assertEquals("2025,2020", first.editionLabel)
        assertEquals("Учебник", first.bookType)
        assertNull(first.series)
        assertEquals("https://reshak.ru/pic/tag_original/vilenkin5_prosv.jpg", first.coverUrl)
        assertEquals("https://reshak.ru/reshebniki/matematika/5/vilenkin_prosv/index.html", first.url)

        val second = books[1]
        assertEquals("Виленкин (Рабочая тетрадь)", second.title)
        assertEquals(listOf("Ткачёва", "Виленкин"), second.authors)
        assertEquals("2023", second.year)
        assertEquals("Рабочая тетрадь", second.bookType)
        assertEquals(listOf("Ткачёва", "Виленкин"), second.authors)
        assertEquals("Школа", second.series)

        val third = books[2]
        assertEquals("Дорофеев (Углубленный)", third.title)
        assertEquals(listOf("Дорофеев", "Петерсон"), third.authors)
        assertNull(third.bookType)
        assertTrue(books.none { it.url.contains("evil.example.org") })
    }

    @Test
    fun `parseTextbooks returns empty list for empty book list`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("math", "Математика")
        val books = ReshakCatalogParser.parseTextbooks(
            "<html><body><div class=\"list_gdz\"></div></body></html>",
            grade,
            subject,
        )
        assertTrue(books.isEmpty())
    }

    @Test
    fun `parseTextbooks throws ParseError when list markup is missing`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("math", "Математика")
        assertThrows(SourceException.ParseError::class.java) {
            ReshakCatalogParser.parseTextbooks("<html><body><p>Пусто</p></body></html>", grade, subject)
        }
    }
}
