package io.github.leistdev.gogdz.data.offline

import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.local.db.OfflineTextbookEntity
import io.github.leistdev.gogdz.data.repository.OfflineStrings
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.model.flattenTasks
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

sealed interface DownloadOutcome {
    data object Success : DownloadOutcome
    data class Failure(val message: String, val retryable: Boolean) : DownloadOutcome
}

/**
 * Логика полной офлайн-загрузки учебника, не зависящая от WorkManager.
 * Скачивает структуру, каждое задание (условие + основное решение + картинки),
 * пропускает уже сохранённые задания и сообщает прогресс.
 */
class TextbookOfflineDownloader(
    private val offlineDao: OfflineDao,
    private val registry: SourceRegistry,
    private val catalogRepository: CatalogRepository,
    private val taskRepository: TaskRepository,
    private val taskSaver: OfflineTaskSaver,
    private val json: Json = JsonCodec.json,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun download(
        textbookId: String,
        onProgress: suspend (done: Int, total: Int) -> Unit,
    ): DownloadOutcome {
        val row = offlineDao.getBook(textbookId)
            ?: return DownloadOutcome.Failure("Учебник не найден", retryable = false)
        val textbook = decodeTextbook(row.textbookJson)
            ?: return DownloadOutcome.Failure("Повреждены данные учебника", retryable = false)
        val source = registry.sources().firstOrNull { it.id == textbook.sourceId }
            ?: return DownloadOutcome.Failure("Источник не найден", retryable = false)

        return try {
            val structure = row.structureJson?.let { decodeStructure(it) }
                ?: catalogRepository.getTaskStructure(source, textbook)
            val structureJson = withContext(Dispatchers.Default) { json.encodeToString(structure) }
            val tasks = structure.flattenTasks()
            val total = tasks.size
            val downloadedIds = offlineDao.getTaskIdsForTextbook(textbookId, OfflineStrings.KIND_TEXTBOOK).toSet()
            var done = tasks.count { it.id in downloadedIds }
            var bytes = row.bytes
            val now = clock()

            offlineDao.upsertBook(
                row.copy(
                    status = OfflineStatus.DOWNLOADING.name,
                    totalTasks = total,
                    doneTasks = done,
                    bytes = bytes,
                    startedAt = row.startedAt.takeIf { it > 0L } ?: now,
                    completedAt = null,
                    updatedAt = now,
                    error = null,
                    structureJson = structureJson,
                ),
            )
            onProgress(done, total)

            for (task in tasks) {
                if (task.id in downloadedIds) continue
                val full = taskRepository.fetchOnlineTask(source, textbook, task)
                bytes += taskSaver.saveTextbookTask(textbook, task, full)
                done++
                val progressAt = clock()
                offlineDao.upsertBook(
                    currentRow(textbookId, row).copy(
                        status = OfflineStatus.DOWNLOADING.name,
                        totalTasks = total,
                        doneTasks = done,
                        bytes = bytes,
                        updatedAt = progressAt,
                        structureJson = structureJson,
                    ),
                )
                onProgress(done, total)
            }

            val finishedAt = clock()
            offlineDao.upsertBook(
                currentRow(textbookId, row).copy(
                    status = OfflineStatus.DOWNLOADED.name,
                    totalTasks = total,
                    doneTasks = total,
                    bytes = bytes,
                    completedAt = finishedAt,
                    updatedAt = finishedAt,
                    error = null,
                    structureJson = structureJson,
                ),
            )
            DownloadOutcome.Success
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: SourceException) {
            DownloadOutcome.Failure(e.message ?: "Ошибка загрузки", retryable = isRetryable(e))
        } catch (_: Exception) {
            DownloadOutcome.Failure("Ошибка загрузки", retryable = true)
        }
    }

    suspend fun markWaiting(textbookId: String) {
        updateStatus(textbookId, OfflineStatus.WAITING_NETWORK, error = null)
    }

    suspend fun markError(textbookId: String, message: String) {
        updateStatus(textbookId, OfflineStatus.ERROR, error = message)
    }

    private suspend fun updateStatus(textbookId: String, status: OfflineStatus, error: String?) {
        val current = offlineDao.getBook(textbookId) ?: return
        offlineDao.upsertBook(
            current.copy(
                status = status.name,
                error = error,
                updatedAt = clock(),
                completedAt = if (status == OfflineStatus.DOWNLOADED) current.completedAt else current.completedAt,
            ),
        )
    }

    private suspend fun currentRow(textbookId: String, fallback: OfflineTextbookEntity): OfflineTextbookEntity =
        offlineDao.getBook(textbookId) ?: fallback

    private fun isRetryable(e: SourceException): Boolean = when (e) {
        is SourceException.NetworkUnavailable -> true
        is SourceException.HttpError -> e.code >= 500 || e.code == 408 || e.code == 413
        is SourceException.Blocked -> false
        is SourceException.ParseError -> false
        is SourceException.NotFound -> false
    }

    private fun decodeTextbook(text: String): Textbook? =
        try {
            json.decodeFromString<Textbook>(text)
        } catch (_: Exception) {
            null
        }

    private fun decodeStructure(text: String): List<TaskSection>? =
        try {
            json.decodeFromString<List<TaskSection>>(text)?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
}
