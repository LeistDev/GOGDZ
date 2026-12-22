package io.github.leistdev.gogdz.ui.screens.textbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.TaskSection
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.FavoritesRepository
import io.github.leistdev.gogdz.domain.repository.HistoryRepository
import io.github.leistdev.gogdz.domain.repository.OfflineDownloadScheduler
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import io.github.leistdev.gogdz.domain.repository.SettingsRepository
import io.github.leistdev.gogdz.ui.common.UiError
import io.github.leistdev.gogdz.ui.common.toUiError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TextbookUiState(
    val loading: Boolean = true,
    val textbook: Textbook? = null,
    val sourceDomain: String? = null,
    val blocks: List<TextbookBlock> = emptyList(),
    val filterQuery: String = "",
    val totalTasks: Int = 0,
    val hasTaskRows: Boolean = false,
    val isFavorite: Boolean = false,
    val offline: OfflineTextbook? = null,
    val error: UiError? = null,
)

class TextbookViewModel(
    private val catalogRepository: CatalogRepository,
    private val registry: SourceRegistry,
    private val favoritesRepository: FavoritesRepository,
    private val offlineRepository: OfflineRepository,
    private val settingsRepository: SettingsRepository,
    private val historyRepository: HistoryRepository,
    private val downloadManager: OfflineDownloadScheduler,
    private val textbookId: String,
) : ViewModel() {

    private data class ContentState(
        val loading: Boolean = true,
        val textbook: Textbook? = null,
        val sourceDomain: String? = null,
        val sections: List<TaskSection> = emptyList(),
        val filterQuery: String = "",
        val error: UiError? = null,
    )

    private val content = MutableStateFlow(ContentState())

    val state: StateFlow<TextbookUiState> = combine(
        content,
        favoritesRepository.favoriteTextbookIds,
        offlineRepository.offlineTextbooks,
    ) { current, favoriteIds, offlineBooks ->
        val filtered = filterTaskSections(current.sections, current.filterQuery)
        val blocks = buildTextbookBlocks(filtered)
        val book = current.textbook
        TextbookUiState(
            loading = current.loading,
            textbook = book,
            sourceDomain = current.sourceDomain,
            blocks = blocks,
            filterQuery = current.filterQuery,
            totalTasks = current.sections.tasksCount(),
            hasTaskRows = blocks.any { it is TextbookBlock.TaskRow },
            isFavorite = book != null && book.id in favoriteIds,
            offline = offlineBooks.firstOrNull { it.textbook.id == book?.id },
            error = current.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TextbookUiState())

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            content.update { it.copy(loading = true, error = null) }
            val textbook = content.value.textbook ?: catalogRepository.getCachedTextbook(textbookId)
            if (textbook == null) {
                content.update { it.copy(loading = false, error = UiError.NOT_FOUND) }
                return@launch
            }
            val source = registry.sources().firstOrNull { it.id == textbook.sourceId }
            if (source == null) {
                content.update { it.copy(textbook = textbook, loading = false, error = UiError.NOT_FOUND) }
                return@launch
            }
            content.update { it.copy(textbook = textbook, sourceDomain = source.domain) }
            try {
                historyRepository.recordTextbook(textbook)
                val offlineBook = offlineRepository.getOfflineTextbook(textbook.id)
                val offlineStructure = if (offlineBook?.status == OfflineStatus.DOWNLOADED) {
                    offlineRepository.getOfflineStructure(textbook.id)
                } else {
                    null
                }
                val sections = offlineStructure ?: catalogRepository.getTaskStructure(source, textbook)
                content.update { it.copy(loading = false, sections = sections, error = null) }
            } catch (e: SourceException) {
                content.update { it.copy(loading = false, error = e.toUiError()) }
            }
        }
    }

    fun onFilterChange(value: String) {
        content.update { it.copy(filterQuery = value) }
    }

    fun toggleFavorite() {
        val textbook = content.value.textbook ?: return
        viewModelScope.launch {
            if (favoritesRepository.isTextbookFavorite(textbook.id)) {
                favoritesRepository.removeFavoriteTextbook(textbook.id)
            } else {
                favoritesRepository.addFavoriteTextbook(textbook)
                if (settingsRepository.currentSettings().autoDownloadFavoriteTextbooks) {
                    downloadManager.requestDownload(textbook)
                }
            }
        }
    }

    fun requestDownload() {
        val textbook = content.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.requestDownload(textbook)
        }
    }

    fun retryDownload() {
        val textbook = content.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.requestDownload(textbook, replace = true)
        }
    }

    fun cancelDownload() {
        val textbook = content.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.cancelDownload(textbook.id)
        }
    }

    fun deleteDownload() {
        val textbook = content.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.deleteTextbook(textbook.id)
        }
    }
}
