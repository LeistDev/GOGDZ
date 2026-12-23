package io.github.leistdev.gogdz.ui.screens.textbook

import app.cash.turbine.test
import io.github.leistdev.gogdz.MainDispatcherRule
import io.github.leistdev.gogdz.data.FakeCatalogRepository
import io.github.leistdev.gogdz.data.FakeFavoritesDao
import io.github.leistdev.gogdz.data.FakeHistoryDao
import io.github.leistdev.gogdz.data.FakeOfflineDownloadScheduler
import io.github.leistdev.gogdz.data.FakeOfflineRepository
import io.github.leistdev.gogdz.data.FakeSettingsRepository
import io.github.leistdev.gogdz.data.FakeSourceAdapter
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.data.repository.DefaultFavoritesRepository
import io.github.leistdev.gogdz.data.repository.DefaultHistoryRepository
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.AppSettings
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.ui.awaitUntil
import io.github.leistdev.gogdz.ui.common.UiError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TextbookViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val catalog = FakeCatalogRepository().apply {
        cachedTextbooks[TestData.textbook.id] = TestData.textbook
        cachedStructures[TestData.textbook.id] = TestData.structure
        structureHandler = { _, _ -> TestData.structure }
    }
    private val offline = FakeOfflineRepository()
    private val favoritesDao = FakeFavoritesDao()
    private val favorites = DefaultFavoritesRepository(
        dao = favoritesDao,
        backgroundDispatcher = mainDispatcherRule.dispatcher,
    )
    private val settings = FakeSettingsRepository()
    private val scheduler = FakeOfflineDownloadScheduler()
    private val history = DefaultHistoryRepository(
        dao = FakeHistoryDao(),
        backgroundDispatcher = mainDispatcherRule.dispatcher,
    )

    private fun createViewModel() = TextbookViewModel(
        catalogRepository = catalog,
        registry = SourceRegistry(listOf(FakeSourceAdapter())),
        favoritesRepository = favorites,
        offlineRepository = offline,
        settingsRepository = settings,
        historyRepository = history,
        downloadManager = scheduler,
        textbookId = TestData.textbook.id,
        computeDispatcher = mainDispatcherRule.dispatcher,
    )

    @Test
    fun `downloads structure from offline copy without touching catalog network`() = runTest {
        offline.booksFlow.value = listOf(
            OfflineTextbook(
                textbook = TestData.textbook,
                status = OfflineStatus.DOWNLOADED,
                totalTasks = 2,
                doneTasks = 2,
            ),
        )
        offline.structures[TestData.textbook.id] = TestData.structure
        catalog.structureHandler = { _, _ -> throw AssertionError("Сеть не должна вызываться для скачанного учебника") }
        val viewModel = createViewModel()

        viewModel.state.test {
            val state = awaitUntil { !it.loading && it.textbook != null }
            assertEquals(TestData.structure, offline.structures[TestData.textbook.id])
            assertEquals(2, state.totalTasks)
            assertTrue(state.hasTaskRows)
            assertEquals(OfflineStatus.DOWNLOADED, state.offline?.status)
            assertEquals("gdz.ru", state.sourceDomain)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `filter hides empty sections and clearing restores all tasks`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            awaitUntil { !it.loading && it.hasTaskRows }
            viewModel.onFilterChange("1.2")
            val filtered = awaitUntil { state ->
                state.filterQuery == "1.2" &&
                    state.blocks.filterIsInstance<TextbookBlock.TaskRow>().sumOf { it.tasks.size } == 1
            }
            assertEquals(1, filtered.blocks.filterIsInstance<TextbookBlock.TaskRow>().sumOf { it.tasks.size })
            assertEquals("1.2", filtered.blocks.filterIsInstance<TextbookBlock.TaskRow>().single().tasks.single().label)
            viewModel.onFilterChange("нет такого")
            val empty = awaitUntil { it.filterQuery == "нет такого" && !it.hasTaskRows }
            assertTrue(empty.blocks.isEmpty())
            viewModel.onFilterChange("")
            val restored = awaitUntil { it.filterQuery.isEmpty() && it.hasTaskRows }
            assertEquals(2, restored.blocks.filterIsInstance<TextbookBlock.TaskRow>().sumOf { it.tasks.size })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `toggle favorite triggers auto download when setting is on and removal does not delete`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            awaitUntil { !it.loading }
            viewModel.toggleFavorite()
            val favorite = awaitUntil { it.isFavorite }
            assertEquals(TestData.textbook, favorite.textbook)
            assertEquals(listOf(TestData.textbook to false), scheduler.requested)
            assertTrue(favorites.isTextbookFavorite(TestData.textbook.id))

            viewModel.toggleFavorite()
            awaitUntil { !it.isFavorite }
            assertFalse(favorites.isTextbookFavorite(TestData.textbook.id))
            assertTrue(scheduler.deleted.isEmpty())
            assertEquals(1, scheduler.requested.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `auto download disabled means favorite only`() = runTest {
        settings.flow.value = AppSettings(autoDownloadFavoriteTextbooks = false)
        val viewModel = createViewModel()
        viewModel.state.test {
            awaitUntil { !it.loading }
            viewModel.toggleFavorite()
            awaitUntil { it.isFavorite }
            assertTrue(scheduler.requested.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `download actions delegate to scheduler`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            awaitUntil { !it.loading }
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.requestDownload()
        viewModel.retryDownload()
        viewModel.cancelDownload()
        viewModel.deleteDownload()

        assertEquals(
            listOf(TestData.textbook to false, TestData.textbook to true),
            scheduler.requested,
        )
        assertEquals(listOf(TestData.textbook.id), scheduler.cancelled)
        assertEquals(listOf(TestData.textbook.id), scheduler.deleted)
    }

    @Test
    fun `missing textbook produces not found error`() = runTest {
        catalog.cachedTextbooks.clear()
        val viewModel = createViewModel()
        viewModel.state.test {
            val state = awaitUntil { !it.loading && it.error != null }
            assertEquals(UiError.NOT_FOUND, state.error)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
