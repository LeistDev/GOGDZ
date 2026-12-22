package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.FakeCacheDao
import io.github.leistdev.gogdz.data.FakeOfflineDao
import io.github.leistdev.gogdz.data.FakeSourceAdapter
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.OfflineTextbookEntity
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DefaultCatalogRepositoryTest {
    private val cacheDao = FakeCacheDao()
    private val offlineDao = FakeOfflineDao()
    private var now = 0L
    private val adapter = FakeSourceAdapter(
        gradesHandler = { listOf(TestData.grade5) },
        structureHandler = { TestData.structure },
        textbooksHandler = { _, _ -> listOf(TestData.textbook) },
    )
    private val repository = DefaultCatalogRepository(
        registry = SourceRegistry(listOf(adapter)),
        cacheDao = cacheDao,
        offlineDao = offlineDao,
        clock = { now },
        catalogTtlMs = 1000L,
    )

    @Test
    fun `fresh cache avoids repeated network request`() = runTest {
        val first = repository.getGrades(TestData.source)
        now = 500L
        val second = repository.getGrades(TestData.source)

        assertEquals(listOf(TestData.grade5), first)
        assertEquals(first, second)
        assertEquals(1, adapter.gradesCalls)
    }

    @Test
    fun `stale cache refreshes from network`() = runTest {
        repository.getGrades(TestData.source)
        now = 2000L

        repository.getGrades(TestData.source)

        assertEquals(2, adapter.gradesCalls)
    }

    @Test
    fun `returns stale cache when network is unavailable`() = runTest {
        val first = repository.getGrades(TestData.source)
        now = 2000L
        adapter.gradesHandler = { throw SourceException.NetworkUnavailable() }

        val fallback = repository.getGrades(TestData.source)

        assertEquals(first, fallback)
        assertEquals(2, adapter.gradesCalls)
    }

    @Test
    fun `throws when network fails and there is no cache`() = runTest {
        adapter.gradesHandler = { throw SourceException.NetworkUnavailable() }

        try {
            repository.getGrades(TestData.source)
            throw AssertionError("Ожидалось исключение")
        } catch (e: SourceException.NetworkUnavailable) {
            // ok
        }
        assertNull(cacheDao.get("grades:gdzru"))
    }

    @Test
    fun `textbooks cache stores per-textbook snapshots`() = runTest {
        repository.getTextbooks(TestData.source, TestData.grade5, TestData.subjectMath)

        assertEquals(TestData.textbook, repository.getCachedTextbook(TestData.textbook.id))
    }

    @Test
    fun `cached textbook falls back to offline record after online cache clear`() = runTest {
        cacheDao.clear()
        val entity = OfflineTextbookEntity(
            textbookId = TestData.textbook.id,
            textbookJson = JsonCodec.json.encodeToString(TestData.textbook),
            status = "DOWNLOADED",
            totalTasks = 1,
            doneTasks = 1,
            bytes = 10,
            startedAt = 0,
            completedAt = 0,
            updatedAt = 0,
            error = null,
        )
        offlineDao.upsertBook(entity)

        assertEquals(TestData.textbook, repository.getCachedTextbook(TestData.textbook.id))
    }

    @Test
    fun `task structure is cached and available via getCachedStructure`() = runTest {
        repository.getTaskStructure(TestData.source, TestData.textbook)
        now = 5000L
        val cached = repository.getCachedStructure(TestData.textbook.id)

        assertEquals(TestData.structure, cached)
        assertEquals(TestData.textbook, repository.getCachedTextbook(TestData.textbook.id))
    }

    @Test
    fun `saveTextbookSnapshot allows resolving textbook later`() = runTest {
        repository.saveTextbookSnapshot(TestData.textbook)
        assertEquals(TestData.textbook, repository.getCachedTextbook(TestData.textbook.id))
    }
}
