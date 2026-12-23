package io.github.leistdev.gogdz.domain.repository

import io.github.leistdev.gogdz.domain.model.AppSettings
import io.github.leistdev.gogdz.domain.model.ContinueTarget
import io.github.leistdev.gogdz.domain.model.FavoriteTask
import io.github.leistdev.gogdz.domain.model.FavoriteTextbook
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.HistoryEntry
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.model.ThemeMode
import io.github.leistdev.gogdz.domain.model.UiStyle
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    suspend fun getGrades(source: Source): List<Grade>
    suspend fun getSubjects(source: Source, grade: Grade): List<Subject>
    suspend fun getTextbooks(source: Source, grade: Grade, subject: Subject): List<Textbook>
    suspend fun getTaskStructure(source: Source, textbook: Textbook): List<TaskSection>
    suspend fun getCachedStructure(textbookId: String): List<TaskSection>?
    suspend fun getCachedTextbook(textbookId: String): Textbook?
    suspend fun saveTextbookSnapshot(textbook: Textbook)
}

interface TaskRepository {
    /** Возвращает сохранённую офлайн-копию задания (учебник или избранное), если она есть. */
    suspend fun getOfflineTask(taskId: String): TaskDetail?

    /**
     * Офлайн-копия, если она есть; иначе сеть с кэшем и откатом на устаревший кэш.
     * Результат всегда содержит основное решение, доступное без сети.
     */
    suspend fun getTask(source: Source, textbook: Textbook, task: TaskSummary): TaskDetail

    /** Загружает полную страницу задания из сети (все издания). Нужен для переключения изданий онлайн. */
    suspend fun fetchOnlineTask(source: Source, textbook: Textbook, task: TaskSummary): TaskDetail
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setUiStyle(style: UiStyle)
    suspend fun setAutoDownloadFavoriteTextbooks(enabled: Boolean)
    suspend fun setAllowMobileDownloads(enabled: Boolean)
    suspend fun currentSettings(): AppSettings
}

interface FavoritesRepository {
    val favoriteTextbooks: Flow<List<FavoriteTextbook>>
    val favoriteTasks: Flow<List<FavoriteTask>>
    val favoriteTextbookIds: Flow<Set<String>>
    val favoriteTaskIds: Flow<Set<String>>

    suspend fun isTextbookFavorite(textbookId: String): Boolean
    suspend fun isTaskFavorite(taskId: String): Boolean
    suspend fun addFavoriteTextbook(textbook: Textbook)
    suspend fun removeFavoriteTextbook(textbookId: String)
    suspend fun addFavoriteTask(textbook: Textbook, task: TaskSummary)
    suspend fun removeFavoriteTask(taskId: String)
}

interface HistoryRepository {
    val continueTarget: Flow<ContinueTarget?>
    val history: Flow<List<HistoryEntry>>

    suspend fun recordTextbook(textbook: Textbook)
    suspend fun recordTask(textbook: Textbook, task: TaskSummary)
    suspend fun clearHistory()
}

interface OfflineRepository {
    val offlineTextbooks: Flow<List<OfflineTextbook>>

    suspend fun getOfflineTextbook(textbookId: String): OfflineTextbook?
    suspend fun getOfflineStructure(textbookId: String): List<TaskSection>?
    suspend fun deleteOfflineTextbook(textbookId: String)
    suspend fun clearAllOffline()
}

interface CacheRepository {
    suspend fun cacheSizeBytes(): Long
    suspend fun clearCache()
}

/** Планировщик офлайн-загрузок, которым пользуются ViewModel-и и настройки. */
interface OfflineDownloadScheduler {
    suspend fun requestDownload(textbook: Textbook, replace: Boolean = false)
    suspend fun cancelDownload(textbookId: String)
    suspend fun deleteTextbook(textbookId: String)
    suspend fun clearAll()
    suspend fun rescheduleWaiting()
}
