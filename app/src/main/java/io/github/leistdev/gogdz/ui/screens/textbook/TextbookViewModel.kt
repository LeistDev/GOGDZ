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
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private data class LoadState(
        val loading: Boolean = true,
        val textbook: Textbook? = null,
        val sourceDomain: String? = null,
        val totalTasks: Int = 0,
        val error: UiError? = null,
    )

    private data class BlocksInput(
        val sections: List<TaskSection>,
        val query: String,
    )

    private data class BlocksResult(
        val blocks: List<TextbookBlock> = emptyList(),
        val hasTaskRows: Boolean = false,
    )

    private val loadState = MutableStateFlow(LoadState())
    private val queryState = MutableStateFlow("")
    private val blocksResult = MutableStateFlow(BlocksResult())
    private var blocksJob: Job? = null
    private var loadedSections: List<TaskSection> = emptyList()

    val state: StateFlow<TextbookUiState> = combine(
        loadState,
        blocksResult,
        queryState,
        favoritesRepository.favoriteTextbookIds,
        offlineRepository.offlineTextbooks,
    ) { load, blocks, query, favoriteIds, offlineBooks ->
        val book = load.textbook
        TextbookUiState(
            loading = load.loading,
            textbook = book,
            sourceDomain = load.sourceDomain,
            blocks = blocks.blocks,
            filterQuery = query,
            totalTasks = load.totalTasks,
            hasTaskRows = blocks.hasTaskRows,
            isFavorite = book != null && book.id in favoriteIds,
            offline = offlineBooks.firstOrNull { it.textbook.id == book?.id },
            error = load.error,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TextbookUiState())

    init {
        load()
    }

    fun load() {
        blocksJob?.cancel()
        viewModelScope.launch {
            loadState.update { it.copy(loading = true, error = null) }
            val textbook = loadState.value.textbook ?: catalogRepository.getCachedTextbook(textbookId)
            if (textbook == null) {
                loadedSections = emptyList()
                blocksResult.value = BlocksResult()
                loadState.update { it.copy(loading = false, error = UiError.NOT_FOUND, totalTasks = 0) }
                return@launch
            }
            val source = registry.sources().firstOrNull { it.id == textbook.sourceId }
            if (source == null) {
                loadedSections = emptyList()
                loadState.update { it.copy(textbook = textbook, loading = false, error = UiError.NOT_FOUND) }
                return@launch
            }
            loadState.update { it.copy(textbook = textbook, sourceDomain = source.domain) }
            try {
                historyRepository.recordTextbook(textbook)
                val offlineBook = offlineRepository.getOfflineTextbook(textbook.id)
                val offlineStructure = if (offlineBook?.status == OfflineStatus.DOWNLOADED) {
                    offlineRepository.getOfflineStructure(textbook.id)
                } else {
                    null
                }
                val sections = offlineStructure ?: catalogRepository.getTaskStructure(source, textbook)
                loadedSections = sections
                // Подсчёт заданий и первичная сборка блоков сетки — в фоне.
                val computed = withContext(computeDispatcher) {
                    val blocks = computeBlocks(sections, queryState.value)
                    ComputedSections(totalTasks = sections.tasksCount(), blocks = blocks)
                }
                blocksResult.value = computed.blocks
                loadState.update { it.copy(loading = false, totalTasks = computed.totalTasks, error = null) }
            } catch (e: SourceException) {
                loadedSections = emptyList()
                loadState.update { it.copy(loading = false, error = e.toUiError()) }
            }
        }
    }

    fun onFilterChange(value: String) {
        // Строка фильтра обновляется сразу (чтобы не терять ввод), сетка — после фонового пересчёта.
        queryState.value = value
        val sections = loadedSections
        if (sections.isEmpty()) return
        blocksJob?.cancel()
        blocksJob = viewModelScope.launch {
            blocksResult.value = withContext(computeDispatcher) { computeBlocks(sections, value) }
        }
    }

    private data class ComputedSections(
        val totalTasks: Int,
        val blocks: BlocksResult,
    )

    private fun computeBlocks(sections: List<TaskSection>, query: String): BlocksResult {
        val filtered = filterTaskSections(sections, query)
        val blocks = buildTextbookBlocks(filtered)
        return BlocksResult(blocks = blocks, hasTaskRows = blocks.any { it is TextbookBlock.TaskRow })
    }

    fun toggleFavorite() {
        val textbook = loadState.value.textbook ?: return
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
        val textbook = loadState.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.requestDownload(textbook)
        }
    }

    fun retryDownload() {
        val textbook = loadState.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.requestDownload(textbook, replace = true)
        }
    }

    fun cancelDownload() {
        val textbook = loadState.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.cancelDownload(textbook.id)
        }
    }

    fun deleteDownload() {
        val textbook = loadState.value.textbook ?: return
        viewModelScope.launch {
            downloadManager.deleteTextbook(textbook.id)
        }
    }
}
