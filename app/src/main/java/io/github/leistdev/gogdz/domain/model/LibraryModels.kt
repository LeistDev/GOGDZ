package io.github.leistdev.gogdz.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode { SYSTEM, DARK, LIGHT }

/**
 * Визуальный стиль интерфейса.
 * OPENCODE_V2 — OpenCode Desktop 2.6.6: слои v2, скруглённые панели и переключатели Desktop.
 * LEGACY — прежний вид GOGDZ: острые углы, старая палитра и pill-переключатели.
 */
@Serializable
enum class UiStyle { OPENCODE_V2, LEGACY }

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val uiStyle: UiStyle = UiStyle.OPENCODE_V2,
    val autoDownloadFavoriteTextbooks: Boolean = true,
    val allowMobileDownloads: Boolean = false,
)

@Serializable
enum class OfflineStatus {
    /** Скачивание поставлено в очередь и ждёт подходящую сеть. */
    WAITING_NETWORK,
    DOWNLOADING,
    DOWNLOADED,
    ERROR,
}

@Serializable
data class OfflineTextbook(
    val textbook: Textbook,
    val status: OfflineStatus,
    val totalTasks: Int = 0,
    val doneTasks: Int = 0,
    val bytes: Long = 0L,
    val startedAt: Long = 0L,
    val completedAt: Long? = null,
    val updatedAt: Long = 0L,
    val error: String? = null,
) {
    val progress: Float
        get() = if (totalTasks <= 0) 0f else (doneTasks.toFloat() / totalTasks).coerceIn(0f, 1f)
}

@Serializable
data class FavoriteTextbook(
    val textbook: Textbook,
    val addedAt: Long,
)

@Serializable
data class FavoriteTask(
    val taskId: String,
    val textbookId: String,
    val taskLabel: String,
    val textbookTitle: String,
    val textbook: Textbook,
    val addedAt: Long,
)

@Serializable
enum class HistoryType { TEXTBOOK, TASK }

@Serializable
data class HistoryEntry(
    val key: String,
    val type: HistoryType,
    val textbookId: String,
    val taskId: String? = null,
    val title: String,
    val subtitle: String? = null,
    val textbook: Textbook,
    val updatedAt: Long,
)

/**
 * Продолжение из истории. Для задания храним и учебник, и id задания,
 * чтобы открыть его напрямую; для учебника taskId == null.
 */
@Serializable
data class ContinueTarget(
    val textbook: Textbook,
    val taskId: String? = null,
    val taskLabel: String? = null,
)
