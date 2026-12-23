package io.github.leistdev.gogdz.ui.screens.settings

import app.cash.turbine.test
import io.github.leistdev.gogdz.MainDispatcherRule
import io.github.leistdev.gogdz.data.FakeCacheRepository
import io.github.leistdev.gogdz.data.FakeHistoryDao
import io.github.leistdev.gogdz.data.FakeOfflineDownloadScheduler
import io.github.leistdev.gogdz.data.FakeSettingsRepository
import io.github.leistdev.gogdz.data.TestData
import io.github.leistdev.gogdz.data.repository.DefaultHistoryRepository
import io.github.leistdev.gogdz.domain.model.AppSettings
import io.github.leistdev.gogdz.domain.model.ThemeMode
import io.github.leistdev.gogdz.domain.model.UiStyle
import io.github.leistdev.gogdz.ui.awaitUntil
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settings = FakeSettingsRepository()
    private val cache = FakeCacheRepository(size = 100L)
    private val historyDao = FakeHistoryDao()
    private val history = DefaultHistoryRepository(
        dao = historyDao,
        backgroundDispatcher = mainDispatcherRule.dispatcher,
    )
    private val scheduler = FakeOfflineDownloadScheduler()

    private fun createViewModel() = SettingsViewModel(settings, cache, history, scheduler)

    @Test
    fun `settings update theme, toggles and reschedules waiting downloads`() = runTest {
        val viewModel = createViewModel()
        viewModel.state.test {
            awaitUntil { it.cacheSizeBytes == 100L }
            viewModel.setTheme(ThemeMode.LIGHT)
            awaitUntil { it.settings.themeMode == ThemeMode.LIGHT }
            viewModel.setTheme(ThemeMode.DARK)
            awaitUntil { it.settings.themeMode == ThemeMode.DARK }
            viewModel.setUiStyle(UiStyle.LEGACY)
            awaitUntil { it.settings.uiStyle == UiStyle.LEGACY }
            viewModel.setUiStyle(UiStyle.OPENCODE_V2)
            awaitUntil { it.settings.uiStyle == UiStyle.OPENCODE_V2 }
            viewModel.setAutoDownload(false)
            awaitUntil { !it.settings.autoDownloadFavoriteTextbooks }
            viewModel.setAllowMobileDownloads(true)
            val state = awaitUntil { it.settings.allowMobileDownloads }
            assertTrue(state.settings.allowMobileDownloads)
            assertEquals(1, scheduler.rescheduled)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(ThemeMode.DARK, settings.flow.value.themeMode)
    }

    @Test
    fun `default settings use dark theme and opencode v2 style`() {
        val defaults = AppSettings()
        assertEquals(ThemeMode.DARK, defaults.themeMode)
        assertEquals(UiStyle.OPENCODE_V2, defaults.uiStyle)
    }

    @Test
    fun `clear cache and history update state and notice`() = runTest {
        history.recordTextbook(TestData.textbook)
        val viewModel = createViewModel()

        viewModel.state.test {
            awaitUntil { it.cacheSizeBytes == 100L }

            viewModel.clearCache()
            val afterCache = awaitUntil { it.notice == SettingsNotice.CACHE_CLEARED }
            assertEquals(0L, afterCache.cacheSizeBytes)
            assertEquals(1, cache.cleared)

            viewModel.clearHistory()
            val afterHistory = awaitUntil { it.notice == SettingsNotice.HISTORY_CLEARED }
            assertEquals(SettingsNotice.HISTORY_CLEARED, afterHistory.notice)
            assertTrue(history.history.first().isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
