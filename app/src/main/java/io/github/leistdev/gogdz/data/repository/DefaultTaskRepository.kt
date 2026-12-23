package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.CacheDao
import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.local.db.OfflineTaskEntity
import io.github.leistdev.gogdz.data.local.db.OnlineCacheEntity
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class DefaultTaskRepository(
    private val registry: SourceRegistry,
    private val cacheDao: CacheDao,
    private val offlineDao: OfflineDao,
    private val json: Json = JsonCodec.json,
    private val clock: () -> Long = System::currentTimeMillis,
    private val taskTtlMs: Long = TASK_TTL_MS,
) : TaskRepository {

    override suspend fun getOfflineTask(taskId: String): TaskDetail? {
        val row = offlineDao.getTaskByTaskId(taskId) ?: return null
        return withContext(Dispatchers.Default) { decodeTask(row.taskJson) }
    }

    override suspend fun getTask(source: Source, textbook: Textbook, task: TaskSummary): TaskDetail {
        // Офлайн-копия (скачанный учебник или избранное задание) открывается сразу и без сети;
        // дополнительные издания при этом запрашиваются отдельно через fetchOnlineTask.
        getOfflineTask(task.id)?.let { return it }

        val key = taskCacheKey(task.id)
        val record = cacheDao.get(key)
        val cached = if (record != null) {
            withContext(Dispatchers.Default) { decodeTask(record.json) }
        } else {
            null
        }
        if (record != null && cached != null && clock() - record.updatedAt in 0 until taskTtlMs) {
            return cached
        }
        return try {
            fetchOnlineTask(source, textbook, task)
        } catch (e: SourceException) {
            if (cached != null) cached else throw e
        }
    }

    override suspend fun fetchOnlineTask(source: Source, textbook: Textbook, task: TaskSummary): TaskDetail {
        // Сеть и Jsoup-разбор страницы задания выполняются вне main thread.
        val fresh = withContext(Dispatchers.IO) { registry.require(source.id).getTask(textbook, task) }
        val encoded = withContext(Dispatchers.Default) { json.encodeToString(fresh) }
        val now = clock()
        cacheDao.put(OnlineCacheEntity(taskCacheKey(task.id), encoded, now))

        // Если у задания уже есть офлайн-снимок, дополняем его названиями изданий,
        // которые доступны только онлайн, не подменяя локальные картинки.
        val offlineRow = offlineDao.getTaskByTaskId(task.id)
        if (offlineRow != null) {
            val offline = withContext(Dispatchers.Default) { decodeTask(offlineRow.taskJson) }
            if (offline != null) {
                val extraTitles = fresh.solutions.drop(1).map { it.title }
                val updated = offline.copy(
                    title = fresh.title,
                    condition = fresh.condition,
                    sourceUrl = fresh.sourceUrl,
                    onlineOnlyVariantTitles = extraTitles,
                )
                val updatedJson = withContext(Dispatchers.Default) { json.encodeToString(updated) }
                offlineDao.upsertTask(offlineRow.copy(taskJson = updatedJson, updatedAt = now))
            }
        }
        return fresh
    }

    private fun taskCacheKey(taskId: String): String = "task:$taskId"

    private fun decodeTask(text: String): TaskDetail? =
        try {
            json.decodeFromString<TaskDetail>(text)
        } catch (_: Exception) {
            null
        }

    companion object {
        const val TASK_TTL_MS = 7L * 24 * 60 * 60 * 1000
    }
}
