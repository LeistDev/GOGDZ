package io.github.leistdev.gogdz.ui.screens.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.repository.OfflineDownloadScheduler
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DownloadsUiState(
    val items: List<OfflineTextbook> = emptyList(),
)

class DownloadsViewModel(
    offlineRepository: OfflineRepository,
    private val downloadManager: OfflineDownloadScheduler,
) : ViewModel() {

    val state: StateFlow<DownloadsUiState> = offlineRepository.offlineTextbooks
        .map { books ->
            DownloadsUiState(
                items = books
                    .filter { it.status == OfflineStatus.DOWNLOADED }
                    .sortedByDescending { it.completedAt ?: 0L },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun delete(textbookId: String) {
        viewModelScope.launch { downloadManager.deleteTextbook(textbookId) }
    }

    fun clearAll() {
        viewModelScope.launch { downloadManager.clearAll() }
    }
}
