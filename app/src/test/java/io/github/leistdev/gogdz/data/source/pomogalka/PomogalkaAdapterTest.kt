package io.github.leistdev.gogdz.data.source.pomogalka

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

class PomogalkaAdapterTest {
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
                "https://pomogalka.me/" -> """
                    <div class="tableLessons"><ul>
                      <li><div class="td td-title">Математика</div><div class="td"><a href="/5-klass/matematika/">5</a></div></li>
                    </ul></div>
                """.trimIndent()
                "https://pomogalka.me/5-klass/matematika/" ->
                    """<div class="books__cont"><div class="books__col"><a class="books__item__link" href="/5-klass/matematika/book/"><img src="/gdz/upload/cover.jpg"></a><div class="books__desc__author">Автор</div></div></div>"""
                else -> error("unexpected url $url")
            }
        })
        val adapter = PomogalkaAdapter(http)
        val grade = Grade("grade-5", 5, "5 класс")
        val subject = Subject("matematika", "Математика")

        val subjects = adapter.getSubjects(grade)
        assertEquals(listOf("matematika"), subjects.map { it.id })

        val books = adapter.getTextbooks(grade, subjects.single())
        assertEquals(1, books.size)
        assertEquals(
            listOf("https://pomogalka.me/", "https://pomogalka.me/5-klass/matematika/"),
            http.requestedTextUrls,
        )
        assertTrue(subject.id.isNotEmpty())
    }

    @Test
    fun `adapter rejects foreign and forbidden urls before network`() = runTest {
        val http = FakeHttpClient()
        val adapter = PomogalkaAdapter(http)
        val foreignBook = Textbook(
            id = "pomogalka:/x",
            sourceId = SourceId("pomogalka"),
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
            url = "https://evil.example.org/5-klass/matematika/book/",
        )
        expectParseError { adapter.getTaskStructure(foreignBook) }

        val forbiddenBook = foreignBook.copy(url = "https://pomogalka.me/users/5-klass/matematika/book/")
        expectParseError { adapter.getTaskStructure(forbiddenBook) }

        val validBook = foreignBook.copy(url = "https://pomogalka.me/5-klass/matematika/book/")
        val forbiddenTask = TaskSummary(
            id = "pomogalka:/x",
            label = "1",
            url = "https://pomogalka.me/img-res/5-klass/1.png",
        )
        expectParseError { adapter.getTask(validBook, forbiddenTask) }

        expectParseError { adapter.getTextbooks(Grade("grade-5", 5, "5 класс"), Subject("Bad Slug!", "Математика")) }
        assertTrue(http.requestedTextUrls.isEmpty())
    }
}
