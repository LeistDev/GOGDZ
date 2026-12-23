package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.FavoriteTaskEntity
import io.github.leistdev.gogdz.data.local.db.FavoriteTextbookEntity
import io.github.leistdev.gogdz.data.local.db.FavoritesDao
import io.github.leistdev.gogdz.domain.model.FavoriteTask
import io.github.leistdev.gogdz.domain.model.FavoriteTextbook
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.FavoritesRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class DefaultFavoritesRepository(
    private val dao: FavoritesDao,
    private val json: Json = JsonCodec.json,
    private val clock: () -> Long = System::currentTimeMillis,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : FavoritesRepository {

    override val favoriteTextbooks: Flow<List<FavoriteTextbook>> =
        dao.observeTextbooks().map { rows ->
            rows.mapNotNull { row ->
                decodeTextbook(row.textbookJson)?.let { FavoriteTextbook(it, row.addedAt) }
            }
        }.flowOn(backgroundDispatcher)

    override val favoriteTasks: Flow<List<FavoriteTask>> =
        dao.observeTasks().map { rows ->
            rows.mapNotNull { row ->
                decodeTextbook(row.textbookJson)?.let { book ->
                    FavoriteTask(
                        taskId = row.taskId,
                        textbookId = row.textbookId,
                        taskLabel = row.taskLabel,
                        textbookTitle = row.textbookTitle,
                        textbook = book,
                        addedAt = row.addedAt,
                    )
                }
            }
        }.flowOn(backgroundDispatcher)

    override val favoriteTextbookIds: Flow<Set<String>> =
        dao.observeTextbooks().map { rows -> rows.map { it.textbookId }.toSet() }
            .flowOn(backgroundDispatcher)

    override val favoriteTaskIds: Flow<Set<String>> =
        dao.observeTasks().map { rows -> rows.map { it.taskId }.toSet() }
            .flowOn(backgroundDispatcher)

    override suspend fun isTextbookFavorite(textbookId: String): Boolean = dao.countTextbook(textbookId) > 0

    override suspend fun isTaskFavorite(taskId: String): Boolean = dao.countTask(taskId) > 0

    override suspend fun addFavoriteTextbook(textbook: Textbook) {
        val encoded = withContext(backgroundDispatcher) { json.encodeToString(textbook) }
        dao.insertTextbook(FavoriteTextbookEntity(textbook.id, encoded, clock()))
    }

    override suspend fun removeFavoriteTextbook(textbookId: String) {
        dao.deleteTextbook(textbookId)
    }

    override suspend fun addFavoriteTask(textbook: Textbook, task: TaskSummary) {
        val textbookJson = withContext(backgroundDispatcher) { json.encodeToString(textbook) }
        val entity = FavoriteTaskEntity(
            taskId = task.id,
            textbookId = textbook.id,
            taskLabel = task.label,
            textbookTitle = textbook.title,
            textbookJson = textbookJson,
            addedAt = clock(),
        )
        dao.insertTask(entity)
    }

    override suspend fun removeFavoriteTask(taskId: String) {
        dao.deleteTask(taskId)
    }

    private fun decodeTextbook(text: String): Textbook? =
        try {
            json.decodeFromString<Textbook>(text)
        } catch (_: Exception) {
            null
        }
}
