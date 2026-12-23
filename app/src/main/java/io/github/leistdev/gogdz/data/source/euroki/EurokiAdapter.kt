package io.github.leistdev.gogdz.data.source.euroki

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

/** Адаптер euroki.org: меню классов и предметов, каталог /gdz/ru/, текстовые и фото-решения. */
class EurokiAdapter(private val http: SourceHttpClient) : SourceAdapter {
    override val source: Source = EurokiUrls.SOURCE

    override suspend fun getGrades(): List<Grade> {
        val html = http.fetchText("${source.baseUrl}/")
        return EurokiCatalogParser.parseGrades(html)
    }

    override suspend fun getSubjects(grade: Grade): List<Subject> {
        requireGrade(grade)
        val html = http.fetchText("${source.baseUrl}/")
        return EurokiCatalogParser.parseSubjects(html, grade)
    }

    override suspend fun getTextbooks(grade: Grade, subject: Subject): List<Textbook> {
        requireGrade(grade)
        if (!EurokiUrls.subjectSlugValid(subject.id)) {
            throw SourceException.ParseError("Некорректный идентификатор предмета")
        }
        val html = http.fetchText(EurokiUrls.subjectUrl(subject.id, grade.number))
        return EurokiCatalogParser.parseTextbooks(html, grade, subject)
    }

    override suspend fun getTaskStructure(textbook: Textbook): List<TaskSection> {
        EurokiUrls.requireBookUrl(textbook.url)
        val html = http.fetchText(textbook.url)
        return EurokiTaskParser.parseTaskStructure(html, textbook)
    }

    override suspend fun getTask(textbook: Textbook, task: TaskSummary): TaskDetail {
        EurokiUrls.requireBookUrl(textbook.url)
        EurokiUrls.requireTaskUrl(task.url)
        val html = http.fetchText(task.url)
        return EurokiTaskParser.parseTask(html, task.url, task.label)
    }

    private fun requireGrade(grade: Grade) {
        if (grade.number !in 1..11) {
            throw SourceException.NotFound("Неизвестный класс: ${grade.number}")
        }
    }
}
