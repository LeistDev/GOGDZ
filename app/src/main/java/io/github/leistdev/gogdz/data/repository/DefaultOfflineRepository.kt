package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.local.db.OfflineTextbookEntity
import io.github.leistdev.gogdz.data.local.offline.OfflineFileStore
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class DefaultOfflineRepository(
    private val dao: OfflineDao,
    private val fileStore: OfflineFileStore,
    private val json: Json = JsonCodec.json,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : OfflineRepository {

    override val offlineTextbooks: Flow<List<OfflineTextbook>> = dao.observeBooks()
        .map { rows -> rows.mapNotNull { it.toDomain(json) } }
        .flowOn(backgroundDispatcher)

    override suspend fun getOfflineTextbook(textbookId: String): OfflineTextbook? =
        withContext(backgroundDispatcher) { dao.getBook(textbookId)?.toDomain(json) }

    override suspend fun getOfflineStructure(textbookId: String): List<TaskSection>? {
        val jsonText = dao.getBook(textbookId)?.structureJson ?: return null
        // Большая структура (тысячи заданий) декодируется в фоне, а не на main thread.
        return withContext(backgroundDispatcher) {
            try {
                json.decodeFromString<List<TaskSection>>(jsonText)
            } catch (_: Exception) {
                null
            }
        }
    }

    override suspend fun deleteOfflineTextbook(textbookId: String) {
        dao.deleteTasksForTextbook(textbookId, OfflineStrings.KIND_TEXTBOOK)
        dao.deleteBook(textbookId)
        fileStore.deleteTextbook(textbookId)
    }

    override suspend fun clearAllOffline() {
        dao.deleteAllTasks()
        dao.deleteAllBooks()
        fileStore.clearAll()
    }
}

object OfflineStrings {
    const val KIND_TEXTBOOK = "textbook"
    const val KIND_FAVORITE = "favorite"
}

fun OfflineTextbookEntity.toDomain(json: Json): OfflineTextbook? {
    val textbook = try {
        json.decodeFromString<Textbook>(textbookJson)
    } catch (_: Exception) {
        return null
    }
    val parsedStatus = OfflineStatus.entries.firstOrNull { it.name == status } ?: OfflineStatus.ERROR
    return OfflineTextbook(
        textbook = textbook,
        status = parsedStatus,
        totalTasks = totalTasks,
        doneTasks = doneTasks,
        bytes = bytes,
        startedAt = startedAt,
        completedAt = completedAt,
        updatedAt = updatedAt,
        error = error,
    )
}
