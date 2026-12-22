package io.github.leistdev.gogdz.data.source.gdzru

import io.github.leistdev.gogdz.data.source.SourceAdapter
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceHttpClient
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook

/**
 * Эталонный адаптер gdz.ru. Ходит только в каталог /class-N/... и на страницы заданий,
 * не обращается к /search, /user, /pay, /test, /about и AI-эндпоинтам (см. robots.txt).
 */
class GdzRuAdapter(private val http: SourceHttpClient) : SourceAdapter {
    override val source: Source = GdzRuUrls.SOURCE

    private val subjectSlugRegex = Regex("^[a-z0-9_\\-]+$")

    override suspend fun getGrades(): List<Grade> {
        val html = http.fetchText("${source.baseUrl}/")
        return GdzRuCatalogParser.parseGrades(html)
    }

    override suspend fun getSubjects(grade: Grade): List<Subject> {
        requireGrade(grade)
        val html = http.fetchText("${source.baseUrl}/class-${grade.number}/")
        return GdzRuCatalogParser.parseSubjects(html, grade)
    }

    override suspend fun getTextbooks(grade: Grade, subject: Subject): List<Textbook> {
        requireGrade(grade)
        if (!subjectSlugRegex.matches(subject.id)) {
            throw SourceException.ParseError("Некорректный идентификатор предмета")
        }
        val html = http.fetchText("${source.baseUrl}/class-${grade.number}/${subject.id}/")
        return GdzRuCatalogParser.parseTextbooks(html, grade, subject)
    }

    override suspend fun getTaskStructure(textbook: Textbook): List<TaskSection> {
        requireOwnUrl(textbook.url)
        val html = http.fetchText(textbook.url)
        return GdzRuTaskParser.parseTaskStructure(html, textbook)
    }

    override suspend fun getTask(textbook: Textbook, task: TaskSummary): TaskDetail {
        requireOwnUrl(textbook.url)
        requireOwnUrl(task.url)
        val html = http.fetchText(task.url)
        return GdzRuTaskParser.parseTask(html, task.url, task.label)
    }

    private fun requireGrade(grade: Grade) {
        if (grade.number !in 1..11) {
            throw SourceException.NotFound("Неизвестный класс: ${grade.number}")
        }
    }

    private fun requireOwnUrl(url: String) {
        if (!GdzRuUrls.isOwnUrl(url, "/class-")) {
            throw SourceException.ParseError("Недопустимый адрес страницы источника")
        }
    }
}
