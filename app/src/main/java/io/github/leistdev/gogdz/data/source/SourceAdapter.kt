package io.github.leistdev.gogdz.data.source

import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook

interface SourceAdapter {
    val source: Source

    suspend fun getGrades(): List<Grade>
    suspend fun getSubjects(grade: Grade): List<Subject>
    suspend fun getTextbooks(grade: Grade, subject: Subject): List<Textbook>
    suspend fun getTaskStructure(textbook: Textbook): List<TaskSection>
    suspend fun getTask(textbook: Textbook, task: TaskSummary): TaskDetail
}

class SourceRegistry(adapters: List<SourceAdapter>) {
    private val ordered = adapters.toList()
    private val byId = ordered.associateBy { it.source.id }

    fun sources(): List<Source> = ordered.map { it.source }

    fun adapter(sourceId: io.github.leistdev.gogdz.domain.model.SourceId): SourceAdapter? = byId[sourceId]

    fun require(sourceId: io.github.leistdev.gogdz.domain.model.SourceId): SourceAdapter =
        byId[sourceId] ?: throw SourceException.NotFound("Источник не найден: ${sourceId.value}")
}
