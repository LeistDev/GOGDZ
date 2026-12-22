package io.github.leistdev.gogdz.ui.screens.downloads

import app.cash.turbine.test
import io.github.leistdev.gogdz.MainDispatcherRule
import io.github.leistdev.gogdz.data.FakeOfflineDownloadScheduler
import io.github.leistdev.gogdz.data.FakeOfflineRepository
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.ui.awaitUntil
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DownloadsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun book(id: String) = TestData.textbook.copy(id = id, title = "Книга $id")

    private fun entry(id: String, status: OfflineStatus, completedAt: Long? = null) = OfflineTextbook(
        textbook = book(id),
        status = status,
        totalTasks = 10,
        doneTasks = 10,
        bytes = 1000,
        completedAt = completedAt,
    )

    @Test
    fun `shows only downloaded textbooks newest first and delegates deletion`() = runTest {
        val offline = FakeOfflineRepository()
        offline.booksFlow.value = listOf(
            entry("old", OfflineStatus.DOWNLOADED, completedAt = 10),
            entry("active", OfflineStatus.DOWNLOADING),
            entry("new", OfflineStatus.DOWNLOADED, completedAt = 20),
            entry("error", OfflineStatus.ERROR),
        )
        val scheduler = FakeOfflineDownloadScheduler()
        val viewModel = DownloadsViewModel(offline, scheduler)

        viewModel.state.test {
            val state = awaitUntil { it.items.size == 2 }
            assertEquals(listOf("new", "old"), state.items.map { it.textbook.id })
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.delete("new")
        viewModel.clearAll()
        assertEquals(listOf("new"), scheduler.deleted)
        assertEquals(1, scheduler.cleared)
    }
}
