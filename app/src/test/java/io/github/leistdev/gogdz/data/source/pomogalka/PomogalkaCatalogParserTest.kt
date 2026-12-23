package io.github.leistdev.gogdz.data.source.pomogalka

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class PomogalkaCatalogParserTest {
    private fun fixture(name: String): String =
        javaClass.getResource("/fixtures/pomogalka/$name")!!.readText(Charsets.UTF_8)

    @Test
    fun `parseGrades finds grades from home links`() {
        val grades = PomogalkaCatalogParser.parseGrades(fixture("home.html"))

        assertEquals(listOf(1, 5, 6, 11), grades.map { it.number })
        assertEquals(listOf("grade-1", "grade-5", "grade-6", "grade-11"), grades.map { it.id })
        assertEquals("5 класс", grades[1].title)
    }

    @Test
    fun `parseGrades throws ParseError on empty markup`() {
        assertThrows(SourceException.ParseError::class.java) {
            PomogalkaCatalogParser.parseGrades("<html><body></body></html>")
        }
    }

    @Test
    fun `parseSubjects reads subject titles and slugs for grade`() {
        val grade = Grade("grade-5", 5, "5 класс")

        val subjects = PomogalkaCatalogParser.parseSubjects(fixture("home.html"), grade)

        assertEquals(listOf("matematika", "russkij-yazyk", "anglijskij-yazyk"), subjects.map { it.id })
        assertEquals(listOf("Математика", "Русский язык", "Английский язык"), subjects.map { it.title })
    }

    @Test
    fun `parseSubjects skips disabled grades and throws when nothing found`() {
        val grade = Grade("grade-2", 2, "2 класс")
        assertThrows(SourceException.ParseError::class.java) {
            PomogalkaCatalogParser.parseSubjects(fixture("home.html"), grade)
        }
    }

    @Test
    fun `parseTextbooks extracts authors, publisher, year and cover`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")

        val books = PomogalkaCatalogParser.parseTextbooks(fixture("subject-math5.html"), grade, subject)

        assertEquals(2, books.size)

        val first = books[0]
        assertEquals(
            "pomogalka:/5-klass/matematika/vilenkin-prosveshchenie/",
            first.id,
        )
        assertEquals("pomogalka", first.sourceId.value)
        assertEquals(5, first.gradeNumber)
        assertEquals("Математика", first.subjectTitle)
        assertEquals("Математика 5 класс", first.title)
        assertEquals(listOf("Виленкин", "Жохов", "Чесноков"), first.authors)
        assertEquals("Просвещение", first.publisher)
        assertEquals("2023", first.year)
        assertEquals("2023", first.editionLabel)
        assertNull(first.bookType)
        assertEquals(
            "https://pomogalka.me/gdz/upload/information_system_15/1/5/7/group_1579/small_group_1579.jpg",
            first.coverUrl,
        )
        assertEquals(
            "https://pomogalka.me/5-klass/matematika/vilenkin-prosveshchenie/",
            first.url,
        )

        val second = books[1]
        assertEquals(listOf("Мерзляк - Дидактические материалы"), second.authors)
        assertEquals("Вентана-Граф", second.publisher)
        assertEquals("2018-2022", second.year)
        assertTrue(books.none { it.url.contains("6-klass") })
        assertTrue(books.none { it.url.contains("algebra") })
        assertTrue(books.none { it.url.contains("evil.example.org") })
    }

    @Test
    fun `parseTextbooks throws ParseError without catalog markup`() {
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")
        assertThrows(SourceException.ParseError::class.java) {
            PomogalkaCatalogParser.parseTextbooks("<html><body><p>Пусто</p></body></html>", grade, subject)
        }
    }
}
