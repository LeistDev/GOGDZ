package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.FakeCacheDao
import io.github.leistdev.gogdz.data.FakeOfflineDao
import io.github.leistdev.gogdz.data.FakeSourceAdapter
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.OfflineTaskEntity
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.SolutionVariant
import io.github.leistdev.gogdz.domain.model.TaskDetail
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultTaskRepositoryTest {
    private val cacheDao = FakeCacheDao()
    private val offlineDao = FakeOfflineDao()
    private var now = 0L
    private val adapter = FakeSourceAdapter(
        taskHandler = { _, task -> TestData.detail(task) },
    )
    private val repository = DefaultTaskRepository(
        registry = SourceRegistry(listOf(adapter)),
        cacheDao = cacheDao,
        offlineDao = offlineDao,
        clock = { now },
        taskTtlMs = 1000L,
    )

    @Test
    fun `offline copy is preferred and does not touch network`() = runTest {
        val offline = TestData.detail().copy(
            solutions = listOf(
                SolutionVariant(
                    id = "v0",
                    title = "Решебник 2026",
                    blocks = listOf(SolutionBlock.Image("file:///data/offline/1.jpg")),
                ),
            ),
        )
        offlineDao.upsertTask(
            OfflineTaskEntity(
                storageKey = "textbook:${TestData.task1.id}",
                taskId = TestData.task1.id,
                textbookId = TestData.textbook.id,
                kind = OfflineStrings.KIND_TEXTBOOK,
                taskJson = JsonCodec.json.encodeToString(offline),
                updatedAt = 1,
            ),
        )

        val loaded = repository.getTask(TestData.source, TestData.textbook, TestData.task1)

        assertEquals(offline, loaded)
        assertEquals(0, adapter.taskCalls)
    }

    @Test
    fun `online task is cached and reused while fresh`() = runTest {
        val first = repository.getTask(TestData.source, TestData.textbook, TestData.task1)
        now = 500L
        val second = repository.getTask(TestData.source, TestData.textbook, TestData.task1)

        assertEquals(first, second)
        assertEquals(1, adapter.taskCalls)
    }

    @Test
    fun `stale task cache is used when network fails`() = runTest {
        val first = repository.getTask(TestData.source, TestData.textbook, TestData.task1)
        now = 5000L
        adapter.taskHandler = { _, _ -> throw SourceException.NetworkUnavailable() }

        val fallback = repository.getTask(TestData.source, TestData.textbook, TestData.task1)

        assertEquals(first, fallback)
        assertEquals(2, adapter.taskCalls)
    }

    @Test
    fun `fetchOnlineTask enriches offline snapshot with online-only variant titles`() = runTest {
        val localImage = "file:///data/offline/2026.jpg"
        val offline = TaskDetail(
            id = TestData.task1.id,
            title = "1.1",
            condition = "Старое условие",
            solutions = listOf(
                SolutionVariant(
                    id = "v0",
                    title = "Решебник 2026",
                    blocks = listOf(SolutionBlock.Image(localImage)),
                ),
            ),
            sourceUrl = TestData.task1.url,
        )
        offlineDao.upsertTask(
            OfflineTaskEntity(
                storageKey = "textbook:${TestData.task1.id}",
                taskId = TestData.task1.id,
                textbookId = TestData.textbook.id,
                kind = OfflineStrings.KIND_TEXTBOOK,
                taskJson = JsonCodec.json.encodeToString(offline),
                updatedAt = 1,
            ),
        )
        val full = TestData.detail(extraTitle = "Решебник 2021")
        adapter.taskHandler = { _, _ -> full }

        val result = repository.fetchOnlineTask(TestData.source, TestData.textbook, TestData.task1)

        assertEquals(full, result)
        val stored = JsonCodec.json.decodeFromString<TaskDetail>(
            offlineDao.getTaskByKey("textbook:${TestData.task1.id}")!!.taskJson,
        )
        assertEquals(listOf("Решебник 2021"), stored.onlineOnlyVariantTitles)
        assertEquals("Условие задания 1.1", stored.condition)
        assertEquals(localImage, (stored.primarySolution!!.blocks.single() as SolutionBlock.Image).url)
        assertTrue(stored.solutions.size == 1)
    }

    @Test
    fun `getOfflineTask returns null when no offline copy exists`() = runTest {
        assertNull(repository.getOfflineTask(TestData.task1.id))
    }
}
