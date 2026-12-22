package io.github.leistdev.gogdz.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "online_cache")
data class OnlineCacheEntity(
    @PrimaryKey val key: String,
    val json: String,
    val updatedAt: Long,
)

@Entity(tableName = "offline_textbooks")
data class OfflineTextbookEntity(
    @PrimaryKey val textbookId: String,
    val textbookJson: String,
    val status: String,
    val totalTasks: Int,
    val doneTasks: Int,
    val bytes: Long,
    val startedAt: Long,
    val completedAt: Long?,
    val updatedAt: Long,
    val error: String?,
    val structureJson: String? = null,
)

@Entity(
    tableName = "offline_tasks",
    indices = [Index("taskId"), Index("textbookId"), Index("kind")],
)
data class OfflineTaskEntity(
    /** textbook:<taskId> или favorite:<taskId> — позволяет хранить копии независимо. */
    @PrimaryKey val storageKey: String,
    val taskId: String,
    val textbookId: String,
    val kind: String,
    val taskJson: String,
    val updatedAt: Long,
)

@Entity(tableName = "favorite_textbooks")
data class FavoriteTextbookEntity(
    @PrimaryKey val textbookId: String,
    val textbookJson: String,
    val addedAt: Long,
)

@Entity(tableName = "favorite_tasks")
data class FavoriteTaskEntity(
    @PrimaryKey val taskId: String,
    val textbookId: String,
    val taskLabel: String,
    val textbookTitle: String,
    val textbookJson: String,
    val addedAt: Long,
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val key: String,
    val type: String,
    val textbookId: String,
    val taskId: String?,
    val title: String,
    val subtitle: String?,
    val textbookJson: String,
    val updatedAt: Long,
)
