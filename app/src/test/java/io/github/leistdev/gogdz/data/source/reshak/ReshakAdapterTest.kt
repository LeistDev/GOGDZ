package io.github.leistdev.gogdz.data.source.reshak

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

class ReshakAdapterTest {
    private suspend fun expectParseError(block: suspend () -> Unit) {
        try {
            block()
            fail("Ожидалась ошибка разбора")
        } catch (e: SourceException.ParseError) {
            // ожидаемо
        }
    }

    @Test
    fun `adapter loads catalog through allowed endpoints`() = runTest {
        val http = FakeHttpClient(textHandler = { url ->
            when (url) {
                "https://reshak.ru/tag/5klass.html" ->
                    """<a href="/tag/5klass_math.html">Математика</a>"""
                "https://reshak.ru/tag/5klass_math.html" ->
                    """<div class="list_gdz"><article class="main_gdz-div"><a href="/reshebniki/matematika/5/vilenkin/index.html"><span class="subjectName">Виленкин</span></a></article></div>"""
                else -> error("unexpected url $url")
            }
        })
        val adapter = ReshakAdapter(http)
        val grade = Grade("grade-5", 5, "5 класс")

        val subjects = adapter.getSubjects(grade)
        assertEquals(listOf("math"), subjects.map { it.id })

        val books = adapter.getTextbooks(grade, subjects.single())
        assertEquals(1, books.size)
        assertEquals(listOf("https://reshak.ru/tag/5klass.html", "https://reshak.ru/tag/5klass_math.html"), http.requestedTextUrls)
    }

    @Test
    fun `adapter rejects foreign urls before network`() = runTest {
        val http = FakeHttpClient()
        val adapter = ReshakAdapter(http)
        val textbook = Textbook(
            id = "reshak:/x",
            sourceId = SourceId("reshak"),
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
            url = "https://evil.example.org/reshebniki/matematika/5/x/index.html",
        )

        expectParseError { adapter.getTaskStructure(textbook) }

        val validBook = textbook.copy(url = "https://reshak.ru/reshebniki/x/index.html")
        val forbiddenTask = TaskSummary(
            id = "reshak:/otvet/otvet1.php?x=1",
            label = "1",
            url = "https://reshak.ru/otvet/otvet1.php?x=1",
        )
        expectParseError { adapter.getTask(validBook, forbiddenTask) }

        val foreignTask = forbiddenTask.copy(url = "https://evil.example.org/otvet/mord7.php?otvet1=1-1")
        expectParseError { adapter.getTask(validBook, foreignTask) }

        val invalidSubject = Subject("Bad Slug!", "Математика")
        expectParseError { adapter.getTextbooks(Grade("grade-5", 5, "5 класс"), invalidSubject) }

        assertTrue(http.requestedTextUrls.isEmpty())
    }
}
