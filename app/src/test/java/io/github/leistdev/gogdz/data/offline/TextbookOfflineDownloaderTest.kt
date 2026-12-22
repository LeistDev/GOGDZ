package io.github.leistdev.gogdz.data.offline

import io.github.leistdev.gogdz.data.FakeHttpClient
import io.github.leistdev.gogdz.data.FakeOfflineDao
import io.github.leistdev.gogdz.data.FakeSourceAdapter
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.data.local.JsonCodec
import io.github.leistdev.gogdz.data.local.db.OfflineTextbookEntity
import io.github.leistdev.gogdz.data.local.offline.OfflineFileStore
import io.github.leistdev.gogdz.data.repository.DefaultOfflineRepository
import io.github.leistdev.gogdz.data.repository.OfflineStrings
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.TaskRepository
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextbookOfflineDownloaderTest {
    private val filesDir: File = Files.createTempDirectory("gogdz-download-test").toFile()
    private val fileStore = OfflineFileStore(filesDir)
    private val offlineDao = FakeOfflineDao()
    private val adapter = FakeSourceAdapter()
    private val registry = SourceRegistry(listOf(adapter))
    private val json = JsonCodec.json

    private val catalogRepository = FakeCatalogRepository(TestData.structure)
    private var taskHandler: suspend (Textbook, TaskSummary) -> TaskDetail = { _, task ->
        TestData.detail(task, imageUrl = "https://gdz.ru/attachments/images/tasks/${task.label}.jpg", extraTitle = "Решебник 2021")
    }
    private val taskRepository = FakeTaskRepository(offlineDao, json) { textbook, task -> taskHandler(textbook, task) }
    private val http = FakeHttpClient(
        bytesHandler = { url -> url.substringAfterLast('/').toByteArray() },
    )
    private val saver = OfflineTaskSaver(fileStore, http, offlineDao, json, clock = { 100L })
    private val downloader = TextbookOfflineDownloader(
        offlineDao = offlineDao,
        registry = registry,
        catalogRepository = catalogRepository,
        taskRepository = taskRepository,
        taskSaver = saver,
        json = json,
        clock = { 100L },
    )

    @After
    fun tearDown() {
        filesDir.deleteRecursively()
    }

    private suspend fun prepareBook(book: Textbook = TestData.textbook) {
        offlineDao.upsertBook(
            OfflineTextbookEntity(
                textbookId = book.id,
                textbookJson = json.encodeToString(book),
                status = OfflineStatus.WAITING_NETWORK.name,
                totalTasks = 0,
                doneTasks = 0,
                bytes = 0,
                startedAt = 0,
                completedAt = null,
                updatedAt = 1,
                error = null,
            ),
        )
    }

    @Test
    fun `downloads all tasks, images and stores offline snapshots`() = runTest {
        prepareBook()
        val progress = mutableListOf<Pair<Int, Int>>()

        val outcome = downloader.download(TestData.textbook.id) { done, total -> progress += done to total }

        assertTrue(outcome is DownloadOutcome.Success)
        val row = offlineDao.getBook(TestData.textbook.id)!!
        assertEquals(OfflineStatus.DOWNLOADED.name, row.status)
        assertEquals(2, row.totalTasks)
        assertEquals(2, row.doneTasks)
        assertEquals(100L, row.completedAt)
        assertTrue(row.bytes > 0L)
        assertEquals((0 to 2) to (2 to 2), progress.first() to progress.last())

        val storedTasks = offlineDao.getTasksForTextbook(TestData.textbook.id, OfflineStrings.KIND_TEXTBOOK)
        assertEquals(2, storedTasks.size)
        val stored = json.decodeFromString<TaskDetail>(storedTasks.first().taskJson)
        assertEquals("1.1", stored.title)
        assertEquals(listOf("Решебник 2021"), stored.onlineOnlyVariantTitles)
        assertEquals(1, stored.solutions.size)
        val imageBlock = stored.primarySolution!!.blocks.filterIsInstance<SolutionBlock.Image>().single()
        assertTrue(imageBlock.url.startsWith(OfflineFileStore.LOCAL_PREFIX))
        val imageFile = OfflineFileStore.fileFromLocalUri(imageBlock.url)
        assertNotNull(imageFile)
        assertTrue(imageFile!!.exists())
        assertEquals(2, http.requestedByteUrls.size)
        assertTrue(http.requestedByteUrls.none { !it.startsWith("https://gdz.ru/attachments/images/tasks/") })
    }

    @Test
    fun `resumes and skips already downloaded tasks`() = runTest {
        prepareBook()
        downloader.download(TestData.textbook.id) { _, _ -> }
        // Сбрасываем статус в ожидание, как при повторном запуске после сбоя; первое задание уже сохранено.
        val row = offlineDao.getBook(TestData.textbook.id)!!
        offlineDao.upsertBook(row.copy(status = OfflineStatus.WAITING_NETWORK.name))
        val beforeCalls = taskRepository.fetchedTasks.toList()
        taskRepository.fetchedTasks.clear()

        val outcome = downloader.download(TestData.textbook.id) { _, _ -> }

        assertTrue(outcome is DownloadOutcome.Success)
        assertEquals(emptyList<TaskSummary>(), taskRepository.fetchedTasks)
        assertTrue(beforeCalls.size == 2)
    }

    @Test
    fun `retryable network error is reported as retryable failure`() = runTest {
        prepareBook()
        taskHandler = { _, _ -> throw SourceException.NetworkUnavailable("Нет сети") }

        val outcome = downloader.download(TestData.textbook.id) { _, _ -> }

        assertTrue(outcome is DownloadOutcome.Failure)
        outcome as DownloadOutcome.Failure
        assertTrue(outcome.retryable)
        assertEquals("Нет сети", outcome.message)
        // Прогресс и структура сохраняются для докачки.
        val row = offlineDao.getBook(TestData.textbook.id)!!
        assertNotNull(row.structureJson)
        assertEquals(2, row.totalTasks)
    }

    @Test
    fun `parse error is not retryable and markError updates status`() = runTest {
        prepareBook()
        taskHandler = { _, _ -> throw SourceException.ParseError("Битая вёрстка") }

        val outcome = downloader.download(TestData.textbook.id) { _, _ -> }
        downloader.markError(TestData.textbook.id, (outcome as DownloadOutcome.Failure).message)

        assertFalse(outcome.retryable)
        val row = offlineDao.getBook(TestData.textbook.id)!!
        assertEquals(OfflineStatus.ERROR.name, row.status)
        assertEquals("Битая вёрстка", row.error)
    }

    @Test
    fun `markWaiting sets waiting status`() = runTest {
        prepareBook()
        downloader.markWaiting(TestData.textbook.id)
        assertEquals(OfflineStatus.WAITING_NETWORK.name, offlineDao.getBook(TestData.textbook.id)!!.status)
    }

    private class FakeCatalogRepository(private val structure: List<TaskSection>) : CatalogRepository {
        override suspend fun getGrades(source: io.github.leistdev.gogdz.domain.model.Source): List<Grade> =
            throw UnsupportedOperationException()

        override suspend fun getSubjects(source: io.github.leistdev.gogdz.domain.model.Source, grade: Grade): List<Subject> =
            throw UnsupportedOperationException()

        override suspend fun getTextbooks(
            source: io.github.leistdev.gogdz.domain.model.Source,
            grade: Grade,
            subject: Subject,
        ): List<Textbook> = throw UnsupportedOperationException()

        override suspend fun getTaskStructure(
            source: io.github.leistdev.gogdz.domain.model.Source,
            textbook: Textbook,
        ): List<TaskSection> = structure

        override suspend fun getCachedStructure(textbookId: String): List<TaskSection>? = null

        override suspend fun getCachedTextbook(textbookId: String): Textbook? = null

        override suspend fun saveTextbookSnapshot(textbook: Textbook) = Unit
    }

    private class FakeTaskRepository(
        private val offlineDao: FakeOfflineDao,
        private val json: Json,
        private val fetch: suspend (Textbook, TaskSummary) -> TaskDetail,
    ) : TaskRepository {
        val fetchedTasks = mutableListOf<TaskSummary>()

        override suspend fun getOfflineTask(taskId: String): TaskDetail? =
            offlineDao.getTaskByTaskId(taskId)?.let { json.decodeFromString<TaskDetail>(it.taskJson) }

        override suspend fun getTask(
            source: io.github.leistdev.gogdz.domain.model.Source,
            textbook: Textbook,
            task: TaskSummary,
        ): TaskDetail = fetch(textbook, task)

        override suspend fun fetchOnlineTask(
            source: io.github.leistdev.gogdz.domain.model.Source,
            textbook: Textbook,
            task: TaskSummary,
        ): TaskDetail {
            fetchedTasks += task
            return fetch(textbook, task)
        }
    }
}
