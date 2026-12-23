package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.CacheDao
import io.github.leistdev.gogdz.data.local.db.OfflineDao
import io.github.leistdev.gogdz.data.local.db.OnlineCacheEntity
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class DefaultCatalogRepository(
    private val registry: SourceRegistry,
    private val cacheDao: CacheDao,
    private val offlineDao: OfflineDao,
    private val json: Json = JsonCodec.json,
    private val clock: () -> Long = System::currentTimeMillis,
    private val catalogTtlMs: Long = CATALOG_TTL_MS,
) : CatalogRepository {

    override suspend fun getGrades(source: Source): List<Grade> =
        cached("grades:${source.id.value}", catalogTtlMs) {
            registry.require(source.id).getGrades()
        }

    override suspend fun getSubjects(source: Source, grade: Grade): List<Subject> =
        cached("subjects:${source.id.value}:${grade.id}", catalogTtlMs) {
            registry.require(source.id).getSubjects(grade)
        }

    override suspend fun getTextbooks(source: Source, grade: Grade, subject: Subject): List<Textbook> =
        cached("textbooks:${source.id.value}:${grade.id}:${subject.id}", catalogTtlMs) {
            val books = registry.require(source.id).getTextbooks(grade, subject)
            val now = clock()
            withContext(Dispatchers.Default) {
                for (book in books) {
                    cacheDao.put(OnlineCacheEntity(snapshotKey(book.id), json.encodeToString(book), now))
                }
            }
            books
        }

    override suspend fun getTaskStructure(source: Source, textbook: Textbook): List<TaskSection> {
        saveTextbookSnapshot(textbook)
        return cached("structure:${textbook.id}", catalogTtlMs) {
            registry.require(source.id).getTaskStructure(textbook)
        }
    }

    override suspend fun getCachedStructure(textbookId: String): List<TaskSection>? {
        val record = cacheDao.get("structure:$textbookId") ?: return null
        return withContext(Dispatchers.Default) { decodeOrNull(record.json) }
    }

    override suspend fun getCachedTextbook(textbookId: String): Textbook? {
        cacheDao.get(snapshotKey(textbookId))?.let { record ->
            withContext(Dispatchers.Default) { decodeOrNull<Textbook>(record.json) }?.let { return it }
        }
        offlineDao.getBook(textbookId)?.let { row ->
            withContext(Dispatchers.Default) { decodeOrNull<Textbook>(row.textbookJson) }?.let { return it }
        }
        return null
    }

    override suspend fun saveTextbookSnapshot(textbook: Textbook) {
        val encoded = withContext(Dispatchers.Default) { json.encodeToString(textbook) }
        cacheDao.put(OnlineCacheEntity(snapshotKey(textbook.id), encoded, clock()))
    }

    private suspend inline fun <reified T> cached(
        key: String,
        ttlMs: Long,
        crossinline fetch: suspend () -> T,
    ): T {
        val record = cacheDao.get(key)
        val decoded = if (record != null) {
            withContext(Dispatchers.Default) { decodeOrNull<T>(record.json) }
        } else {
            null
        }
        if (record != null && decoded != null && clock() - record.updatedAt in 0 until ttlMs) {
            return decoded
        }
        return try {
            // Сетевой запрос, декодирование страницы и Jsoup-разбор не должны блокировать main thread.
            val fresh = withContext(Dispatchers.IO) { fetch() }
            val encoded = withContext(Dispatchers.Default) { json.encodeToString(fresh) }
            cacheDao.put(OnlineCacheEntity(key, encoded, clock()))
            fresh
        } catch (e: SourceException) {
            if (decoded != null) decoded else throw e
        }
    }

    private inline fun <reified T> decodeOrNull(text: String): T? =
        try {
            json.decodeFromString<T>(text)
        } catch (_: Exception) {
            null
        }

    private fun snapshotKey(textbookId: String): String = "textbook:$textbookId"

    companion object {
        const val CATALOG_TTL_MS = 24L * 60 * 60 * 1000
    }
}
