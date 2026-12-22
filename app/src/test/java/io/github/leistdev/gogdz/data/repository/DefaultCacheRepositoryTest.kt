package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.FakeCacheDao
import io.github.leistdev.gogdz.data.local.db.OnlineCacheEntity
import io.github.leistdev.gogdz.data.local.offline.OfflineFileStore
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultCacheRepositoryTest {
    @Test
    fun `cache size includes json cache and image cache`() = runTest {
        val root = Files.createTempDirectory("gogdz-cache-test").toFile()
        try {
            val cacheDao = FakeCacheDao()
            cacheDao.put(OnlineCacheEntity("k", "12345", 0))
            val imageDir = File(root, "image_cache").apply { mkdirs() }
            File(imageDir, "a.jpg").writeBytes(ByteArray(7))
            val repo = DefaultCacheRepository(cacheDao, imageDir)

            assertEquals(5L + 7L, repo.cacheSizeBytes())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `clearCache does not touch offline files`() = runTest {
        val filesDir = Files.createTempDirectory("gogdz-files-test").toFile()
        try {
            val cacheDao = FakeCacheDao()
            cacheDao.put(OnlineCacheEntity("k", "data", 0))
            val imageDir = File(filesDir.parentFile, "capture-image-cache").apply { mkdirs() }
            File(imageDir, "a.jpg").writeBytes(ByteArray(3))

            val fileStore = OfflineFileStore(filesDir)
            val imagesDir = fileStore.textbookImagesDir("book-1")
            val offlineImage = fileStore.writeImage(imagesDir, "https://gdz.ru/attachments/images/tasks/1.jpg", byteArrayOf(1, 2))
            assertNotNull(offlineImage)
            assertTrue(offlineImage.exists())

            val repo = DefaultCacheRepository(cacheDao, imageDir)
            repo.clearCache()

            assertTrue(cacheDao.entries.isEmpty())
            assertFalse(imageDir.exists())
            assertTrue(offlineImage.exists())
        } finally {
            filesDir.deleteRecursively()
            File(filesDir.parentFile, "capture-image-cache").deleteRecursively()
        }
    }
}
