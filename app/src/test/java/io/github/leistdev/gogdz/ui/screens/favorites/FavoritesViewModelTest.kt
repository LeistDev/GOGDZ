package io.github.leistdev.gogdz.ui.screens.favorites

import app.cash.turbine.test
import io.github.leistdev.gogdz.MainDispatcherRule
import io.github.leistdev.gogdz.data.FakeCatalogRepository
import io.github.leistdev.gogdz.data.FakeFavoritesDao
import io.github.leistdev.gogdz.data.FakeOfflineRepository
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.data.repository.DefaultFavoritesRepository
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.ui.awaitUntil
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class FavoritesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val favorites = DefaultFavoritesRepository(
        dao = FakeFavoritesDao(),
        backgroundDispatcher = mainDispatcherRule.dispatcher,
    )
    private val offline = FakeOfflineRepository()
    private val catalog = FakeCatalogRepository()

    private fun createViewModel() = FavoritesViewModel(favorites, offline, catalog)

    @Test
    fun `shows favorite textbooks with offline status and favorite tasks`() = runTest {
        favorites.addFavoriteTextbook(TestData.textbook)
        favorites.addFavoriteTask(TestData.textbook, TestData.task1)
        offline.booksFlow.value = listOf(
            OfflineTextbook(
                textbook = TestData.textbook,
                status = OfflineStatus.DOWNLOADED,
                totalTasks = 1,
                doneTasks = 1,
            ),
        )
        val viewModel = createViewModel()

        viewModel.state.test {
            val state = awaitUntil { it.textbooks.size == 1 && it.tasks.size == 1 }
            assertEquals(TestData.textbook, state.textbooks.single().textbook)
            assertEquals(OfflineStatus.DOWNLOADED, state.offlineByTextbookId[TestData.textbook.id]?.status)
            assertEquals("1.1", state.tasks.single().taskLabel)

            viewModel.removeFavoriteTextbook(TestData.textbook.id)
            val afterRemove = awaitUntil { it.textbooks.isEmpty() }
            assertEquals(1, afterRemove.tasks.size)
            assertTrue(offline.cleared == 0)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `open textbook saves snapshot and emits navigation event`() = runTest {
        val viewModel = createViewModel()
        viewModel.events.test {
            viewModel.openTextbook(TestData.textbook)
            assertEquals(
                FavoritesViewModel.FavoritesEvent.OpenTextbook(TestData.textbook.id),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(TestData.textbook), catalog.savedSnapshots)
    }

    @Test
    fun `open task saves textbook snapshot and emits task event`() = runTest {
        favorites.addFavoriteTask(TestData.textbook, TestData.task1)
        val savedTask = favorites.favoriteTasks.let { flow ->
            var value: io.github.leistdev.gogdz.domain.model.FavoriteTask? = null
            flow.test {
                value = awaitItem().single()
                cancelAndIgnoreRemainingEvents()
            }
            value!!
        }
        val viewModel = createViewModel()
        viewModel.events.test {
            viewModel.openTask(savedTask)
            assertEquals(
                FavoritesViewModel.FavoritesEvent.OpenTask(TestData.textbook.id, TestData.task1.id),
                awaitItem(),
            )
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf(TestData.textbook), catalog.savedSnapshots)
    }
}
