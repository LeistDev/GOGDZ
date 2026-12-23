package io.github.leistdev.gogdz.data

import io.github.leistdev.gogdz.data.local.db.CacheDao
import io.github.leistdev.gogdz.data.local.db.FavoriteTaskEntity
import io.github.leistdev.gogdz.data.local.db.FavoriteTextbookEntity
import io.github.leistdev.gogdz.data.local.db.FavoritesDao
import io.github.leistdev.gogdz.data.local.db.HistoryDao
import io.github.leistdev.gogdz.data.local.db.HistoryEntity
import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.local.db.OfflineTaskEntity
import io.github.leistdev.gogdz.data.local.db.OfflineTextbookEntity
import io.github.leistdev.gogdz.data.local.db.OnlineCacheEntity
import io.github.leistdev.gogdz.data.source.SourceAdapter
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceHttpClient
import io.github.leistdev.gogdz.data.source.gdzru.GdzRuUrls
import io.github.leistdev.gogdz.domain.model.AppSettings
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.model.ThemeMode
import io.github.leistdev.gogdz.domain.model.UiStyle
import io.github.leistdev.gogdz.domain.repository.CacheRepository
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.OfflineDownloadScheduler
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import io.github.leistdev.gogdz.domain.repository.SettingsRepository
import io.github.leistdev.gogdz.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeCacheDao : CacheDao {
    val entries = LinkedHashMap<String, OnlineCacheEntity>()

    override suspend fun get(key: String): OnlineCacheEntity? = entries[key]

    override suspend fun put(entity: OnlineCacheEntity) {
        entries[entity.key] = entity
    }

    override suspend fun clear() = entries.clear()

    override suspend fun remove(key: String) {
        entries.remove(key)
    }

    override suspend fun sizeBytes(): Long = entries.values.sumOf { it.json.toByteArray().size.toLong() }
}

class FakeOfflineDao : OfflineDao {
    private val books = MutableStateFlow<List<OfflineTextbookEntity>>(emptyList())
    val tasks = LinkedHashMap<String, OfflineTaskEntity>()
    private val bookMap = LinkedHashMap<String, OfflineTextbookEntity>()

    override fun observeBooks(): Flow<List<OfflineTextbookEntity>> = books

    override suspend fun getBook(textbookId: String): OfflineTextbookEntity? = bookMap[textbookId]

    override suspend fun getAllBooks(): List<OfflineTextbookEntity> = bookMap.values.toList()

    override suspend fun getBooksByStatus(status: String): List<OfflineTextbookEntity> =
        bookMap.values.filter { it.status == status }

    override suspend fun upsertBook(entity: OfflineTextbookEntity) {
        bookMap[entity.textbookId] = entity
        books.value = bookMap.values.toList()
    }

    override suspend fun deleteBook(textbookId: String) {
        bookMap.remove(textbookId)
        books.value = bookMap.values.toList()
    }

    override suspend fun deleteAllBooks() {
        bookMap.clear()
        books.value = emptyList()
    }

    override suspend fun getTaskByTaskId(taskId: String): OfflineTaskEntity? =
        tasks.values.filter { it.taskId == taskId }.maxByOrNull { it.updatedAt }

    override suspend fun getTaskByKey(storageKey: String): OfflineTaskEntity? = tasks[storageKey]

    override suspend fun getTasksForTextbook(textbookId: String, kind: String): List<OfflineTaskEntity> =
        tasks.values.filter { it.textbookId == textbookId && it.kind == kind }

    override suspend fun getTaskIdsForTextbook(textbookId: String, kind: String): List<String> =
        getTasksForTextbook(textbookId, kind).map { it.taskId }

    override suspend fun upsertTask(entity: OfflineTaskEntity) {
        tasks[entity.storageKey] = entity
    }

    override suspend fun deleteTasksForTextbook(textbookId: String, kind: String) {
        tasks.entries.removeAll { it.value.textbookId == textbookId && it.value.kind == kind }
    }

    override suspend fun deleteAllTasks() = tasks.clear()
}

class FakeFavoritesDao : FavoritesDao {
    private val textbooks = MutableStateFlow<List<FavoriteTextbookEntity>>(emptyList())
    private val tasks = MutableStateFlow<List<FavoriteTaskEntity>>(emptyList())

    override fun observeTextbooks(): Flow<List<FavoriteTextbookEntity>> = textbooks

    override fun observeTasks(): Flow<List<FavoriteTaskEntity>> = tasks

    override suspend fun insertTextbook(entity: FavoriteTextbookEntity) {
        textbooks.value = textbooks.value.filter { it.textbookId != entity.textbookId } + entity
    }

    override suspend fun insertTask(entity: FavoriteTaskEntity) {
        tasks.value = tasks.value.filter { it.taskId != entity.taskId } + entity
    }

    override suspend fun deleteTextbook(textbookId: String) {
        textbooks.value = textbooks.value.filter { it.textbookId != textbookId }
    }

    override suspend fun deleteTask(taskId: String) {
        tasks.value = tasks.value.filter { it.taskId != taskId }
    }

    override suspend fun countTextbook(textbookId: String): Int =
        textbooks.value.count { it.textbookId == textbookId }

    override suspend fun countTask(taskId: String): Int = tasks.value.count { it.taskId == taskId }
}

class FakeHistoryDao : HistoryDao {
    private val entries = MutableStateFlow<List<HistoryEntity>>(emptyList())

    override fun observeLatest(): Flow<HistoryEntity?> = entries.map { it.firstOrNull() }

    override fun observeAll(): Flow<List<HistoryEntity>> = entries

    override suspend fun upsert(entity: HistoryEntity) {
        entries.value = (entries.value.filter { it.key != entity.key } + entity)
            .sortedByDescending { it.updatedAt }
    }

    override suspend fun trim(limit: Int) {
        entries.value = entries.value.sortedByDescending { it.updatedAt }.take(limit)
    }

    override suspend fun clear() {
        entries.value = emptyList()
    }
}

class FakeHttpClient(
    private val textHandler: suspend (String) -> String = { throw SourceException.NotFound() },
    private val bytesHandler: suspend (String) -> ByteArray = { throw SourceException.NotFound() },
) : SourceHttpClient {
    val requestedTextUrls = mutableListOf<String>()
    val requestedByteUrls = mutableListOf<String>()

    override suspend fun fetchText(url: String): String {
        requestedTextUrls += url
        return textHandler(url)
    }

    override suspend fun fetchBytes(url: String, maxBytes: Long): ByteArray {
        requestedByteUrls += url
        return bytesHandler(url)
    }
}

class FakeSourceAdapter(
    override val source: Source = GdzRuUrls.SOURCE,
    var gradesHandler: suspend () -> List<Grade> = { emptyList() },
    var subjectsHandler: suspend (Grade) -> List<Subject> = { emptyList() },
    var textbooksHandler: suspend (Grade, Subject) -> List<Textbook> = { _, _ -> emptyList() },
    var structureHandler: suspend (Textbook) -> List<TaskSection> = { emptyList() },
    var taskHandler: suspend (Textbook, TaskSummary) -> TaskDetail = { _, _ -> throw SourceException.NotFound() },
) : SourceAdapter {
    var gradesCalls = 0
    var structureCalls = 0
    var taskCalls = 0

    override suspend fun getGrades(): List<Grade> {
        gradesCalls++
        return gradesHandler()
    }

    override suspend fun getSubjects(grade: Grade): List<Subject> = subjectsHandler(grade)

    override suspend fun getTextbooks(grade: Grade, subject: Subject): List<Textbook> =
        textbooksHandler(grade, subject)

    override suspend fun getTaskStructure(textbook: Textbook): List<TaskSection> {
        structureCalls++
        return structureHandler(textbook)
    }

    override suspend fun getTask(textbook: Textbook, task: TaskSummary): TaskDetail {
        taskCalls++
        return taskHandler(textbook, task)
    }
}

class FakeCatalogRepository(
    var gradesHandler: suspend (Source) -> List<Grade> = { emptyList() },
    var subjectsHandler: suspend (Source, Grade) -> List<Subject> = { _, _ -> emptyList() },
    var textbooksHandler: suspend (Source, Grade, Subject) -> List<Textbook> = { _, _, _ -> emptyList() },
    var structureHandler: suspend (Source, Textbook) -> List<TaskSection> = { _, _ -> emptyList() },
) : CatalogRepository {
    val cachedTextbooks = mutableMapOf<String, Textbook>()
    val cachedStructures = mutableMapOf<String, List<TaskSection>>()
    val savedSnapshots = mutableListOf<Textbook>()

    override suspend fun getGrades(source: Source): List<Grade> = gradesHandler(source)

    override suspend fun getSubjects(source: Source, grade: Grade): List<Subject> = subjectsHandler(source, grade)

    override suspend fun getTextbooks(source: Source, grade: Grade, subject: Subject): List<Textbook> =
        textbooksHandler(source, grade, subject)

    override suspend fun getTaskStructure(source: Source, textbook: Textbook): List<TaskSection> {
        val structure = structureHandler(source, textbook)
        cachedStructures[textbook.id] = structure
        return structure
    }

    override suspend fun getCachedStructure(textbookId: String): List<TaskSection>? = cachedStructures[textbookId]

    override suspend fun getCachedTextbook(textbookId: String): Textbook? = cachedTextbooks[textbookId]

    override suspend fun saveTextbookSnapshot(textbook: Textbook) {
        savedSnapshots += textbook
        cachedTextbooks[textbook.id] = textbook
    }
}

class FakeTaskRepository : TaskRepository {
    val offlineTasks = mutableMapOf<String, TaskDetail>()
    var getTaskHandler: suspend (Source, Textbook, TaskSummary) -> TaskDetail = { _, _, task ->
        offlineTasks[task.id] ?: throw SourceException.NotFound()
    }
    var fetchOnlineHandler: suspend (Source, Textbook, TaskSummary) -> TaskDetail = { _, _, _ ->
        throw SourceException.NetworkUnavailable()
    }
    val getTaskCalls = mutableListOf<String>()
    val fetchOnlineCalls = mutableListOf<String>()

    override suspend fun getOfflineTask(taskId: String): TaskDetail? = offlineTasks[taskId]

    override suspend fun getTask(source: Source, textbook: Textbook, task: TaskSummary): TaskDetail {
        getTaskCalls += task.id
        return getTaskHandler(source, textbook, task)
    }

    override suspend fun fetchOnlineTask(source: Source, textbook: Textbook, task: TaskSummary): TaskDetail {
        fetchOnlineCalls += task.id
        return fetchOnlineHandler(source, textbook, task)
    }
}

class FakeOfflineRepository : OfflineRepository {
    val booksFlow = MutableStateFlow<List<OfflineTextbook>>(emptyList())
    val structures = mutableMapOf<String, List<TaskSection>>()
    val deleted = mutableListOf<String>()
    var cleared = 0

    override val offlineTextbooks: Flow<List<OfflineTextbook>> = booksFlow

    override suspend fun getOfflineTextbook(textbookId: String): OfflineTextbook? =
        booksFlow.value.firstOrNull { it.textbook.id == textbookId }

    override suspend fun getOfflineStructure(textbookId: String): List<TaskSection>? = structures[textbookId]

    override suspend fun deleteOfflineTextbook(textbookId: String) {
        deleted += textbookId
        booksFlow.value = booksFlow.value.filter { it.textbook.id != textbookId }
    }

    override suspend fun clearAllOffline() {
        cleared++
        booksFlow.value = emptyList()
        structures.clear()
    }
}

class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    val flow = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = flow

    override suspend fun setThemeMode(mode: ThemeMode) {
        flow.value = flow.value.copy(themeMode = mode)
    }

    override suspend fun setUiStyle(style: UiStyle) {
        flow.value = flow.value.copy(uiStyle = style)
    }

    override suspend fun setAutoDownloadFavoriteTextbooks(enabled: Boolean) {
        flow.value = flow.value.copy(autoDownloadFavoriteTextbooks = enabled)
    }

    override suspend fun setAllowMobileDownloads(enabled: Boolean) {
        flow.value = flow.value.copy(allowMobileDownloads = enabled)
    }

    override suspend fun currentSettings(): AppSettings = flow.value
}

class FakeOfflineDownloadScheduler : OfflineDownloadScheduler {
    val requested = mutableListOf<Pair<Textbook, Boolean>>()
    val cancelled = mutableListOf<String>()
    val deleted = mutableListOf<String>()
    var cleared = 0
    var rescheduled = 0

    override suspend fun requestDownload(textbook: Textbook, replace: Boolean) {
        requested += textbook to replace
    }

    override suspend fun cancelDownload(textbookId: String) {
        cancelled += textbookId
    }

    override suspend fun deleteTextbook(textbookId: String) {
        deleted += textbookId
    }

    override suspend fun clearAll() {
        cleared++
    }

    override suspend fun rescheduleWaiting() {
        rescheduled++
    }
}

class FakeCacheRepository(var size: Long = 0L) : CacheRepository {
    var cleared = 0

    override suspend fun cacheSizeBytes(): Long = size

    override suspend fun clearCache() {
        cleared++
        size = 0L
    }
}
