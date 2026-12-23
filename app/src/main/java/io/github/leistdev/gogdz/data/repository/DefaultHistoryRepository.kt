package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.HistoryDao
import io.github.leistdev.gogdz.data.local.db.HistoryEntity
import io.github.leistdev.gogdz.domain.model.ContinueTarget
import io.github.leistdev.gogdz.domain.model.HistoryEntry
import io.github.leistdev.gogdz.domain.model.HistoryType
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.HistoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class DefaultHistoryRepository(
    private val dao: HistoryDao,
    private val json: Json = JsonCodec.json,
    private val clock: () -> Long = System::currentTimeMillis,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : HistoryRepository {

    override val continueTarget: Flow<ContinueTarget?> = dao.observeLatest().map { row ->
        row?.let { entity ->
            decodeTextbook(entity.textbookJson)?.let { book ->
                ContinueTarget(
                    textbook = book,
                    taskId = if (entity.type == HistoryType.TASK.name) entity.taskId else null,
                    taskLabel = if (entity.type == HistoryType.TASK.name) entity.title else null,
                )
            }
        }
    }.flowOn(backgroundDispatcher)

    override val history: Flow<List<HistoryEntry>> = dao.observeAll().map { rows ->
        rows.mapNotNull { row ->
            decodeTextbook(row.textbookJson)?.let { book ->
                HistoryEntry(
                    key = row.key,
                    type = if (row.type == HistoryType.TASK.name) HistoryType.TASK else HistoryType.TEXTBOOK,
                    textbookId = row.textbookId,
                    taskId = row.taskId,
                    title = row.title,
                    subtitle = row.subtitle,
                    textbook = book,
                    updatedAt = row.updatedAt,
                )
            }
        }
    }.flowOn(backgroundDispatcher)

    override suspend fun recordTextbook(textbook: Textbook) {
        val textbookJson = withContext(backgroundDispatcher) { json.encodeToString(textbook) }
        dao.upsert(
            HistoryEntity(
                key = "textbook:${textbook.id}",
                type = HistoryType.TEXTBOOK.name,
                textbookId = textbook.id,
                taskId = null,
                title = textbook.title,
                subtitle = textbook.authors.joinToString(", ").ifBlank { textbook.subjectTitle },
                textbookJson = textbookJson,
                updatedAt = clock(),
            ),
        )
        dao.trim(MAX_HISTORY)
    }

    override suspend fun recordTask(textbook: Textbook, task: TaskSummary) {
        val textbookJson = withContext(backgroundDispatcher) { json.encodeToString(textbook) }
        dao.upsert(
            HistoryEntity(
                key = "task:${task.id}",
                type = HistoryType.TASK.name,
                textbookId = textbook.id,
                taskId = task.id,
                title = task.label,
                subtitle = textbook.title,
                textbookJson = textbookJson,
                updatedAt = clock(),
            ),
        )
        dao.trim(MAX_HISTORY)
    }

    override suspend fun clearHistory() {
        dao.clear()
    }

    private fun decodeTextbook(text: String): Textbook? =
        try {
            json.decodeFromString<Textbook>(text)
        } catch (_: Exception) {
            null
        }

    companion object {
        const val MAX_HISTORY = 50
    }
}
