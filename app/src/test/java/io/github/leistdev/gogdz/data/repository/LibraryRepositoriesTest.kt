package io.github.leistdev.gogdz.data.repository

import io.github.leistdev.gogdz.data.FakeFavoritesDao
import io.github.leistdev.gogdz.data.FakeHistoryDao
import io.github.leistdev.gogdz.data.TestData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryRepositoriesTest {
    @Test
    fun `favorites store snapshots and expose ids`() = runTest {
        var now = 10L
        val repo = DefaultFavoritesRepository(
            FakeFavoritesDao(),
            clock = { now },
            backgroundDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        repo.addFavoriteTextbook(TestData.textbook)
        repo.addFavoriteTask(TestData.textbook, TestData.task1)

        assertTrue(repo.isTextbookFavorite(TestData.textbook.id))
        assertTrue(repo.isTaskFavorite(TestData.task1.id))
        assertEquals(setOf(TestData.textbook.id), repo.favoriteTextbookIds.first())
        assertEquals(setOf(TestData.task1.id), repo.favoriteTaskIds.first())
        val favorites = repo.favoriteTextbooks.first()
        assertEquals(TestData.textbook, favorites.single().textbook)
        val favoriteTasks = repo.favoriteTasks.first()
        assertEquals("1.1", favoriteTasks.single().taskLabel)
        assertEquals(TestData.textbook.title, favoriteTasks.single().textbookTitle)
        assertEquals(TestData.textbook, favoriteTasks.single().textbook)

        repo.removeFavoriteTextbook(TestData.textbook.id)
        repo.removeFavoriteTask(TestData.task1.id)
        assertFalse(repo.isTextbookFavorite(TestData.textbook.id))
        assertFalse(repo.isTaskFavorite(TestData.task1.id))
        assertTrue(repo.favoriteTextbooks.first().isEmpty())
        assertTrue(repo.favoriteTasks.first().isEmpty())
    }

    @Test
    fun `history records continue target and clears`() = runTest {
        var now = 0L
        val repo = DefaultHistoryRepository(
            FakeHistoryDao(),
            clock = { now },
            backgroundDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        repo.recordTextbook(TestData.textbook)
        now = 10L
        var target = repo.continueTarget.first()
        assertEquals(TestData.textbook, target!!.textbook)
        assertNull(target.taskId)

        now = 20L
        repo.recordTask(TestData.textbook, TestData.task1)
        target = repo.continueTarget.first()
        assertEquals(TestData.task1.id, target!!.taskId)
        assertEquals("1.1", target.taskLabel)
        assertEquals(2, repo.history.first().size)

        repo.clearHistory()
        assertNull(repo.continueTarget.first())
        assertTrue(repo.history.first().isEmpty())
    }

    @Test
    fun `history keeps at most 50 latest entries`() = runTest {
        var now = 0L
        val repo = DefaultHistoryRepository(
            FakeHistoryDao(),
            clock = { now },
            backgroundDispatcher = UnconfinedTestDispatcher(testScheduler),
        )

        repeat(60) { index ->
            now = index.toLong()
            repo.recordTask(TestData.textbook, TestData.task1.copy(id = "task-$index", label = "$index"))
        }

        val entries = repo.history.first()
        assertEquals(50, entries.size)
        assertEquals("59", entries.first().title)
    }
}
