package io.github.leistdev.gogdz.data.source.euroki

import io.github.leistdev.gogdz.data.FakeHttpClient
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.SourceId
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class EurokiAdapterTest {
    private suspend fun expectParseError(block: suspend () -> Unit) {
        try {
            block()
            fail("Ожидалась ошибка разбора")
        } catch (_: SourceException.ParseError) {
            // ожидаемо
        }
    }

    @Test
    fun `adapter loads catalog through allowed endpoints`() = runTest {
        val http = FakeHttpClient(textHandler = { url ->
            when (url) {
                "https://www.euroki.org/" -> """<a href="/gdz/ru/matematika/5_klass">Математика</a>"""
                "https://www.euroki.org/gdz/ru/matematika/5_klass" ->
                    """<div class="books-catalog"><div class="books-grid"><a class="book-grid-card" href="/gdz/ru/matematika/5_klass/book-1"><h3 class="book-grid-card__title">Математика 5 класс</h3></a></div></div>"""
                else -> error("unexpected url $url")
            }
        })
        val adapter = EurokiAdapter(http)
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")

        val subjects = adapter.getSubjects(grade)
        assertEquals(listOf("matematika"), subjects.map { it.id })

        val books = adapter.getTextbooks(grade, subjects.single())
        assertEquals(1, books.size)
        assertEquals(
            listOf("https://www.euroki.org/", "https://www.euroki.org/gdz/ru/matematika/5_klass"),
            http.requestedTextUrls,
        )
        assertTrue(subject.id.isNotEmpty())
    }

    @Test
    fun `adapter rejects foreign urls before network`() = runTest {
        val http = FakeHttpClient()
        val adapter = EurokiAdapter(http)
        val foreignBook = Textbook(
            id = "euroki:/x",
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
            url = "https://evil.example.org/gdz/ru/matematika/5_klass/book-1",
        )
        expectParseError { adapter.getTaskStructure(foreignBook) }

        val validBook = foreignBook.copy(url = "https://www.euroki.org/gdz/ru/matematika/5_klass/book-1")
        val foreignTask = TaskSummary(
            id = "euroki:/x",
            label = "1",
            url = "https://www.euroki.org/search?q=1",
        )
        expectParseError { adapter.getTask(validBook, foreignTask) }

        expectParseError { adapter.getTextbooks(Grade("grade-5", 5, "5 класс"), Subject("Bad Slug!", "Математика")) }

        assertTrue(http.requestedTextUrls.isEmpty())
    }
}
