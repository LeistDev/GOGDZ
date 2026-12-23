package io.github.leistdev.gogdz.ui.screens.task

import app.cash.turbine.test
import io.github.leistdev.gogdz.MainDispatcherRule
import io.github.leistdev.gogdz.data.FakeCatalogRepository
import io.github.leistdev.gogdz.data.FakeFavoritesDao
import io.github.leistdev.gogdz.data.FakeHistoryDao
import io.github.leistdev.gogdz.data.FakeOfflineRepository
import io.github.leistdev.gogdz.data.FakeSourceAdapter
import io.github.leistdev.gogdz.data.FakeTaskRepository
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.data.repository.DefaultFavoritesRepository
import io.github.leistdev.gogdz.data.repository.DefaultHistoryRepository
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.ui.awaitUntil
import io.github.leistdev.gogdz.ui.common.UiError
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TaskViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalog = FakeCatalogRepository().apply {
        cachedTextbooks[TestData.textbook.id] = TestData.textbook
        cachedStructures[TestData.textbook.id] = TestData.structure
        structureHandler = { _, _ -> TestData.structure }
    }
    private val offline = FakeOfflineRepository()
    private val taskRepository = FakeTaskRepository()
    private val favorites = DefaultFavoritesRepository(
        dao = FakeFavoritesDao(),
        backgroundDispatcher = mainDispatcherRule.dispatcher,
    )
    private val history = DefaultHistoryRepository(
        dao = FakeHistoryDao(),
        backgroundDispatcher = mainDispatcherRule.dispatcher,
    )
    private val cachedFavoriteTasks = mutableListOf<Pair<Textbook, TaskSummary>>()

    private fun createViewModel(taskId: String = TestData.task1.id) = TaskViewModel(
        catalogRepository = catalog,
        offlineRepository = offline,
        taskRepository = taskRepository,
        favoritesRepository = favorites,
        historyRepository = history,
        registry = SourceRegistry(listOf(FakeSourceAdapter())),
        textbookId = TestData.textbook.id,
        taskId = taskId,
        onCacheFavoriteTask = { textbook, task -> cachedFavoriteTasks += textbook to task },
    )

    @Test
    fun `offline snapshot opens with online-only editions and reports notice when switching fails`() = runTest {
        taskRepository.offlineTasks[TestData.task1.id] = TestData.offlineDetail(
            onlineOnlyTitles = listOf("Решебник 2021"),
        )
        val viewModel = createViewModel()

        viewModel.state.test {
            val loaded = awaitUntil { !it.loading && it.detail != null }
            assertEquals(listOf("Решебник 2026", "Решебник 2021"), loaded.editions)
            assertEquals(0, loaded.selectedEditionIndex)
            assertEquals("1.1", loaded.task?.label)
            assertTrue(loaded.isFavorite.not())
            assertEquals("1.1", history.history.first().first().title)

            viewModel.selectEdition(1)
            val notice = awaitUntil { it.notice == TaskNotice.ONLINE_ONLY && !it.loadingOnlineEdition }
            assertEquals(1, notice.selectedEditionIndex)
            assertEquals(listOf(TestData.task1.id), taskRepository.fetchOnlineCalls)

            viewModel.selectEdition(0)
            val primary = awaitUntil { it.selectedEditionIndex == 0 && it.notice == null }
            assertEquals("Решебник 2026", primary.editions[0])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `selecting online-only edition fetches full task and shows the chosen variant`() = runTest {
        taskRepository.offlineTasks[TestData.task1.id] = TestData.offlineDetail(
            onlineOnlyTitles = listOf("Решебник 2021"),
        )
        taskRepository.fetchOnlineHandler = { _, _, task -> TestData.detail(task, extraTitle = "Решебник 2021") }
        val viewModel = createViewModel()

        viewModel.state.test {
            awaitUntil { !it.loading && it.detail != null }
            viewModel.selectEdition(1)
            val state = awaitUntil { it.detail?.solutions?.size == 2 && !it.loadingOnlineEdition && it.notice == null }
            assertEquals(1, state.selectedEditionIndex)
            assertEquals(listOf("Решебник 2026", "Решебник 2021"), state.editions)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `next and previous switch tasks without changing route and record history`() = runTest {
        taskRepository.getTaskHandler = { _, _, task -> TestData.detail(task) }
        val viewModel = createViewModel(TestData.task1.id)

        viewModel.state.test {
            val first = awaitUntil { !it.loading && it.task?.id == TestData.task1.id }
            assertFalse(first.hasPrevious)
            assertTrue(first.hasNext)

            viewModel.goToNext()
            val second = awaitUntil { !it.loading && it.task?.id == TestData.task2.id }
            assertTrue(second.hasPrevious)
            assertFalse(second.hasNext)
            assertEquals(listOf(TestData.task1.id, TestData.task2.id), taskRepository.getTaskCalls)
            assertEquals("1.2", history.history.first().first().title)

            viewModel.goToPrevious()
            val back = awaitUntil { !it.loading && it.task?.id == TestData.task1.id }
            assertTrue(back.hasNext)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toggle favorite saves favorite and schedules offline copy`() = runTest {
        taskRepository.getTaskHandler = { _, _, task -> TestData.detail(task) }
        val viewModel = createViewModel()

        viewModel.state.test {
            awaitUntil { !it.loading && it.detail != null }
            viewModel.toggleFavorite()
            awaitUntil { it.isFavorite }
            assertTrue(favorites.isTaskFavorite(TestData.task1.id))
            assertEquals(listOf(TestData.textbook to TestData.task1), cachedFavoriteTasks)

            viewModel.toggleFavorite()
            awaitUntil { !it.isFavorite }
            assertFalse(favorites.isTaskFavorite(TestData.task1.id))
            assertEquals(1, cachedFavoriteTasks.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `error state retries loading current task`() = runTest {
        taskRepository.getTaskHandler = { _, _, _ -> throw SourceException.NetworkUnavailable() }
        val viewModel = createViewModel()

        viewModel.state.test {
            val error = awaitUntil { !it.loading && it.error != null }
            assertEquals(UiError.NETWORK, error.error)

            taskRepository.getTaskHandler = { _, _, task -> TestData.detail(task) }
            viewModel.retry()
            val loaded = awaitUntil { !it.loading && it.detail != null && it.error == null }
            assertNull(loaded.error)
            assertEquals("1.1", loaded.task?.label)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
