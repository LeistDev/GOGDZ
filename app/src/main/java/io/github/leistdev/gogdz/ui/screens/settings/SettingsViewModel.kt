package io.github.leistdev.gogdz.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.domain.model.AppSettings
import io.github.leistdev.gogdz.domain.model.ThemeMode
import io.github.leistdev.gogdz.domain.model.UiStyle
import io.github.leistdev.gogdz.domain.repository.CacheRepository
import io.github.leistdev.gogdz.domain.repository.HistoryRepository
import io.github.leistdev.gogdz.domain.repository.OfflineDownloadScheduler
import io.github.leistdev.gogdz.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SettingsNotice { CACHE_CLEARED, HISTORY_CLEARED }

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val cacheSizeBytes: Long = 0L,
    val notice: SettingsNotice? = null,
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val cacheRepository: CacheRepository,
    private val historyRepository: HistoryRepository,
    private val downloadManager: OfflineDownloadScheduler,
) : ViewModel() {

    private data class Content(
        val cacheSizeBytes: Long = 0L,
        val notice: SettingsNotice? = null,
    )

    private val content = MutableStateFlow(Content())

    val state: StateFlow<SettingsUiState> = combine(settingsRepository.settings, content) { settings, current ->
        SettingsUiState(
            settings = settings,
            cacheSizeBytes = current.cacheSizeBytes,
            notice = current.notice,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    init {
        refreshCacheSize()
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            content.update { it.copy(cacheSizeBytes = cacheRepository.cacheSizeBytes()) }
        }
    }

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setUiStyle(style: UiStyle) {
        viewModelScope.launch { settingsRepository.setUiStyle(style) }
    }

    fun setAutoDownload(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoDownloadFavoriteTextbooks(enabled) }
    }

    fun setAllowMobileDownloads(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setAllowMobileDownloads(enabled)
            downloadManager.rescheduleWaiting()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            cacheRepository.clearCache()
            content.update {
                it.copy(
                    cacheSizeBytes = cacheRepository.cacheSizeBytes(),
                    notice = SettingsNotice.CACHE_CLEARED,
                )
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
            content.update { it.copy(notice = SettingsNotice.HISTORY_CLEARED) }
        }
    }
}
