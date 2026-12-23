package io.github.leistdev.gogdz.data.source.euroki

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EurokiCatalogParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/euroki/$name")!!.readText(Charsets.UTF_8)

    @Test
    fun `parseGrades finds grades from menu`() {
        val grades = EurokiCatalogParser.parseGrades(fixture("home.html"))

        assertEquals(listOf(2, 5, 7), grades.map { it.number })
        assertEquals(listOf("grade-2", "grade-5", "grade-7"), grades.map { it.id })
        assertEquals("7 класс", grades.last().title)
    }

    @Test
    fun `parseGrades throws ParseError on empty markup`() {
        assertThrows(SourceException.ParseError::class.java) {
            EurokiCatalogParser.parseGrades("<html><body></body></html>")
        }
    }

    @Test
    fun `parseSubjects keeps only subjects of current grade`() {
        val grade = Grade("grade-5", 5, "5 класс")

        val subjects = EurokiCatalogParser.parseSubjects(fixture("home.html"), grade)

        assertEquals(listOf("matematika", "russkiy"), subjects.map { it.id })
        assertEquals(listOf("Математика", "Русский"), subjects.map { it.title })
    }

    @Test
    fun `parseSubjects throws ParseError when no subjects found`() {
        val grade = Grade("grade-9", 9, "9 класс")
        assertThrows(SourceException.ParseError::class.java) {
            EurokiCatalogParser.parseSubjects(fixture("home.html"), grade)
        }
    }

    @Test
    fun `parseTextbooks extracts meta, section type, cover and stable ids`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")

        val books = EurokiCatalogParser.parseTextbooks(fixture("subject-math5.html"), grade, subject)

        assertEquals(3, books.size)

        val first = books[0]
        assertEquals(
            "euroki:/gdz/ru/matematika/5_klass/reshebnik-po-matematike-5-klass-vilenkin-fgos-409",
            first.id,
        )
        assertEquals("euroki", first.sourceId.value)
        assertEquals(5, first.gradeNumber)
        assertEquals("Математика", first.subjectTitle)
        assertEquals("Математика 5 класс ФГОС", first.title)
        assertEquals(listOf("Виленкин", "Жохов", "Чесноков"), first.authors)
        assertEquals("2023-2024", first.year)
        assertEquals("2023-2024", first.editionLabel)
        assertEquals("Учебник", first.bookType)
        assertEquals("1, 2", first.part)
        assertEquals("Школа России", first.series)
        assertEquals(
            "https://imgs.euroki.org/system/books/covers/000/005/195/mid/cover.jpg?1542306338",
            first.coverUrl,
        )
        assertEquals(
            "https://www.euroki.org/gdz/ru/matematika/5_klass/reshebnik-po-matematike-5-klass-vilenkin-fgos-409",
            first.url,
        )

        val second = books[1]
        assertEquals(listOf("Мерзляк", "Полонский", "Якир"), second.authors)
        assertEquals("2020-2021", second.year)
        assertEquals("Учебник", second.bookType)

        val third = books[2]
        assertEquals("Рабочая тетрадь по математике 5 класс", third.title)
        assertEquals(listOf("Мерзляк"), third.authors)
        assertEquals("2022", third.year)
        assertEquals("рабочая тетрадь", third.bookType)
        assertTrue(books.none { it.url.contains("algebra/5_klass") })
        assertTrue(books.none { it.url.contains("evil.example.org") })
    }

    @Test
    fun `parseTextbooks returns empty list for empty catalog`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")
        val books = EurokiCatalogParser.parseTextbooks(
            "<html><body><div class=\"books-catalog\"><div class=\"books-grid\"></div></div></body></html>",
            grade,
            subject,
        )
        assertTrue(books.isEmpty())
    }

    @Test
    fun `parseTextbooks throws ParseError without catalog markup`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")
        assertThrows(SourceException.ParseError::class.java) {
            EurokiCatalogParser.parseTextbooks("<html><body><p>Пусто</p></body></html>", grade, subject)
        }
    }
}
