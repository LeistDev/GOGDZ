package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.local.db.CacheDao
import io.github.leistdev.gogdz.domain.repository.CacheRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Онлайн-кэш: JSON-снимки каталогов/заданий в Room и дисковый кэш изображений Coil.
 * Офлайн-учебники (filesDir/offline), избранное и история не затрагиваются.
 */
class DefaultCacheRepository(
    private val cacheDao: CacheDao,
    private val imageCacheDir: File?,
    private val onBeforeImageClear: () -> Unit = {},
) : CacheRepository {

    override suspend fun cacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        val jsonBytes = cacheDao.sizeBytes()
        val imageBytes = imageCacheDir?.let { dir ->
            if (dir.exists()) dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() } else 0L
        } ?: 0L
        jsonBytes + imageBytes
    }

    override suspend fun clearCache() = withContext(Dispatchers.IO) {
        onBeforeImageClear()
        cacheDao.clear()
        imageCacheDir?.deleteRecursively()
        Unit
    }
}
