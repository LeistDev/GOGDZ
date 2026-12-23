package io.github.leistdev.gogdz.data.source.pomogalka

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

/** Адаптер pomogalka.me: каталог 1–11 классы, предметы из таблицы на главной, тексты и картинки решений. */
class PomogalkaAdapter(private val http: SourceHttpClient) : SourceAdapter {
    override val source: Source = PomogalkaUrls.SOURCE

    override suspend fun getGrades(): List<Grade> {
        val html = http.fetchText("${source.baseUrl}/")
        return PomogalkaCatalogParser.parseGrades(html)
    }

    override suspend fun getSubjects(grade: Grade): List<Subject> {
        requireGrade(grade)
        val html = http.fetchText("${source.baseUrl}/")
        return PomogalkaCatalogParser.parseSubjects(html, grade)
    }

    override suspend fun getTextbooks(grade: Grade, subject: Subject): List<Textbook> {
        requireGrade(grade)
        if (!PomogalkaUrls.subjectSlugValid(subject.id)) {
            throw SourceException.ParseError("Некорректный идентификатор предмета")
        }
        val html = http.fetchText(PomogalkaUrls.subjectUrl(grade.number, subject.id))
        return PomogalkaCatalogParser.parseTextbooks(html, grade, subject)
    }

    override suspend fun getTaskStructure(textbook: Textbook): List<TaskSection> {
        PomogalkaUrls.requireBookUrl(textbook.url)
        val html = http.fetchText(textbook.url)
        return PomogalkaTaskParser.parseTaskStructure(html, textbook)
    }

    override suspend fun getTask(textbook: Textbook, task: TaskSummary): TaskDetail {
        PomogalkaUrls.requireBookUrl(textbook.url)
        PomogalkaUrls.requireTaskUrl(task.url)
        val html = http.fetchText(task.url)
        return PomogalkaTaskParser.parseTask(html, task.url, task.label)
    }

    private fun requireGrade(grade: Grade) {
        if (grade.number !in 1..11) {
            throw SourceException.NotFound("Неизвестный класс: ${grade.number}")
        }
    }
}
