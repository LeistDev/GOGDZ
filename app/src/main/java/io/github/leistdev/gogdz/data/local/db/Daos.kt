package io.github.leistdev.gogdz.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CacheDao {
    @Query("SELECT * FROM online_cache WHERE `key` = :key")
    suspend fun get(key: String): OnlineCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: OnlineCacheEntity)

    @Query("DELETE FROM online_cache")
    suspend fun clear()

    @Query("DELETE FROM online_cache WHERE `key` = :key")
    suspend fun remove(key: String)

    @Query("SELECT COALESCE(SUM(LENGTH(CAST(json AS BLOB))), 0) FROM online_cache")
    suspend fun sizeBytes(): Long
}

@Dao
interface OfflineDao {
    @Query("SELECT * FROM offline_textbooks ORDER BY updatedAt DESC")
    fun observeBooks(): Flow<List<OfflineTextbookEntity>>

    @Query("SELECT * FROM offline_textbooks WHERE textbookId = :textbookId")
    suspend fun getBook(textbookId: String): OfflineTextbookEntity?

    @Query("SELECT * FROM offline_textbooks")
    suspend fun getAllBooks(): List<OfflineTextbookEntity>

    @Query("SELECT * FROM offline_textbooks WHERE status = :status")
    suspend fun getBooksByStatus(status: String): List<OfflineTextbookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(entity: OfflineTextbookEntity)

    @Query("DELETE FROM offline_textbooks WHERE textbookId = :textbookId")
    suspend fun deleteBook(textbookId: String)

    @Query("DELETE FROM offline_textbooks")
    suspend fun deleteAllBooks()

    @Query("SELECT * FROM offline_tasks WHERE taskId = :taskId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getTaskByTaskId(taskId: String): OfflineTaskEntity?

    @Query("SELECT * FROM offline_tasks WHERE `storageKey` = :storageKey")
    suspend fun getTaskByKey(storageKey: String): OfflineTaskEntity?

    @Query("SELECT * FROM offline_tasks WHERE textbookId = :textbookId AND kind = :kind")
    suspend fun getTasksForTextbook(textbookId: String, kind: String): List<OfflineTaskEntity>

    @Query("SELECT taskId FROM offline_tasks WHERE textbookId = :textbookId AND kind = :kind")
    suspend fun getTaskIdsForTextbook(textbookId: String, kind: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(entity: OfflineTaskEntity)

    @Query("DELETE FROM offline_tasks WHERE textbookId = :textbookId AND kind = :kind")
    suspend fun deleteTasksForTextbook(textbookId: String, kind: String)

    @Query("DELETE FROM offline_tasks")
    suspend fun deleteAllTasks()
}

@Dao
interface FavoritesDao {
    @Query("SELECT * FROM favorite_textbooks ORDER BY addedAt DESC")
    fun observeTextbooks(): Flow<List<FavoriteTextbookEntity>>

    @Query("SELECT * FROM favorite_tasks ORDER BY addedAt DESC")
    fun observeTasks(): Flow<List<FavoriteTaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTextbook(entity: FavoriteTextbookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(entity: FavoriteTaskEntity)

    @Query("DELETE FROM favorite_textbooks WHERE textbookId = :textbookId")
    suspend fun deleteTextbook(textbookId: String)

    @Query("DELETE FROM favorite_tasks WHERE taskId = :taskId")
    suspend fun deleteTask(taskId: String)

    @Query("SELECT COUNT(*) FROM favorite_textbooks WHERE textbookId = :textbookId")
    suspend fun countTextbook(textbookId: String): Int

    @Query("SELECT COUNT(*) FROM favorite_tasks WHERE taskId = :taskId")
    suspend fun countTask(taskId: String): Int
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history ORDER BY updatedAt DESC LIMIT 1")
    fun observeLatest(): Flow<HistoryEntity?>

    @Query("SELECT * FROM history ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HistoryEntity)

    @Query(
        "DELETE FROM history WHERE `key` NOT IN " +
            "(SELECT `key` FROM history ORDER BY updatedAt DESC LIMIT :limit)",
    )
    suspend fun trim(limit: Int)

    @Query("DELETE FROM history")
    suspend fun clear()
}
