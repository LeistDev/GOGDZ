package io.github.leistdev.gogdz.data.source.reshak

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

/** Адаптер reshak.ru: классы и предметы через /tag/, учебники через каталог, задания через /otvet/. */
class ReshakAdapter(private val http: SourceHttpClient) : SourceAdapter {
    override val source: Source = ReshakUrls.SOURCE

    private val slugRegex = Regex("^[a-z0-9_\\-]+$")

    override suspend fun getGrades(): List<Grade> {
        val html = http.fetchText("${source.baseUrl}/")
        return ReshakCatalogParser.parseGrades(html)
    }

    override suspend fun getSubjects(grade: Grade): List<Subject> {
        requireGrade(grade)
        val html = http.fetchText("${source.baseUrl}/tag/${grade.number}klass.html")
        return ReshakCatalogParser.parseSubjects(html, grade)
    }

    override suspend fun getTextbooks(grade: Grade, subject: Subject): List<Textbook> {
        requireGrade(grade)
        if (!slugRegex.matches(subject.id)) {
            throw SourceException.ParseError("Некорректный идентификатор предмета")
        }
        val html = http.fetchText("${source.baseUrl}/tag/${grade.number}klass_${subject.id}.html")
        return ReshakCatalogParser.parseTextbooks(html, grade, subject)
    }

    override suspend fun getTaskStructure(textbook: Textbook): List<TaskSection> {
        ReshakUrls.requireBookUrl(textbook.url)
        val html = http.fetchText(textbook.url)
        return ReshakTaskParser.parseTaskStructure(html, textbook)
    }

    override suspend fun getTask(textbook: Textbook, task: TaskSummary): TaskDetail {
        ReshakUrls.requireBookUrl(textbook.url)
        ReshakUrls.requireTaskUrl(task.url)
        val html = http.fetchText(task.url)
        return ReshakTaskParser.parseTask(html, task.url, task.label)
    }

    private fun requireGrade(grade: Grade) {
        if (grade.number !in 1..11) {
            throw SourceException.NotFound("Неизвестный класс: ${grade.number}")
        }
    }
}
