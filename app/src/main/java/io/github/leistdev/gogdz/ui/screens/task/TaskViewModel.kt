package io.github.leistdev.gogdz.ui.screens.task

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.TaskDetail
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.model.flattenTasks
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.FavoritesRepository
import io.github.leistdev.gogdz.domain.repository.HistoryRepository
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import io.github.leistdev.gogdz.domain.repository.TaskRepository
import io.github.leistdev.gogdz.ui.common.UiError
import io.github.leistdev.gogdz.ui.common.toUiError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class TaskNotice { ONLINE_ONLY }

data class TaskUiState(
    val loading: Boolean = true,
    val textbook: Textbook? = null,
    val task: TaskSummary? = null,
    val detail: TaskDetail? = null,
    val sourceDomain: String? = null,
    val editions: List<String> = emptyList(),
    val selectedEditionIndex: Int = 0,
    val notice: TaskNotice? = null,
    val loadingOnlineEdition: Boolean = false,
    val isFavorite: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val error: UiError? = null,
)

class TaskViewModel(
    private val catalogRepository: CatalogRepository,
    private val offlineRepository: OfflineRepository,
    private val taskRepository: TaskRepository,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val registry: SourceRegistry,
    private val textbookId: String,
    private val taskId: String,
    private val onCacheFavoriteTask: (Textbook, TaskSummary) -> Unit,
) : ViewModel() {

    private val _state = MutableStateFlow(TaskUiState())
    val state: StateFlow<TaskUiState> = _state.asStateFlow()

    private var currentTextbook: Textbook? = null
    private var currentSource: Source? = null
    private var structureTasks: List<TaskSummary> = emptyList()
    private var currentTask: TaskSummary? = null
    private var currentDetail: TaskDetail? = null
    private var loadJob: Job? = null

    init {
        loadInitial()
    }

    private fun loadInitial() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = TaskUiState(loading = true)
            val textbook = catalogRepository.getCachedTextbook(textbookId)
                ?: offlineRepository.getOfflineTextbook(textbookId)?.textbook
            if (textbook == null) {
                _state.update { it.copy(loading = false, error = UiError.NOT_FOUND) }
                return@launch
            }
            val source = registry.sources().firstOrNull { it.id == textbook.sourceId }
            if (source == null) {
                _state.update { it.copy(loading = false, error = UiError.NOT_FOUND) }
                return@launch
            }
            currentTextbook = textbook
            currentSource = source

            val structure = offlineRepository.getOfflineStructure(textbook.id)
                ?: catalogRepository.getCachedStructure(textbook.id)
                ?: try {
                    catalogRepository.getTaskStructure(source, textbook)
                } catch (_: SourceException) {
                    emptyList()
                }
            structureTasks = withContext(Dispatchers.Default) { structure.flattenTasks() }

            val summary = structureTasks.firstOrNull { it.id == taskId }
                ?: taskRepository.getOfflineTask(taskId)?.let { offline ->
                    TaskSummary(id = taskId, label = offline.title, url = offline.sourceUrl)
                }
            if (summary == null) {
                _state.update { it.copy(loading = false, error = UiError.NOT_FOUND) }
                return@launch
            }
            currentTask = summary
            loadTask(summary)
        }
    }

    private suspend fun loadTask(task: TaskSummary) {
        val textbook = currentTextbook ?: return
        val source = currentSource ?: return
        _state.update {
            it.copy(
                loading = true,
                error = null,
                notice = null,
                loadingOnlineEdition = false,
                selectedEditionIndex = 0,
            )
        }
        try {
            val detail = taskRepository.getTask(source, textbook, task)
            historyRepository.recordTask(textbook, task)
            currentTask = task
            currentDetail = detail
            val favorite = favoritesRepository.isTaskFavorite(task.id)
            publish(task = task, detail = detail, selectedEditionIndex = 0, notice = null, loadingOnline = false, favorite = favorite)
        } catch (e: SourceException) {
            _state.update { it.copy(loading = false, error = e.toUiError(), detail = null) }
        }
    }

    private fun publish(
        task: TaskSummary,
        detail: TaskDetail,
        selectedEditionIndex: Int,
        notice: TaskNotice?,
        loadingOnline: Boolean,
        favorite: Boolean,
    ) {
        val index = structureTasks.indexOfFirst { it.id == task.id }
        val editions = detail.solutions.map { it.title } + detail.onlineOnlyVariantTitles
        currentTask = task
        currentDetail = detail
        _state.update {
            it.copy(
                loading = false,
                textbook = currentTextbook,
                task = task,
                detail = detail,
                sourceDomain = currentSource?.domain,
                editions = editions,
                selectedEditionIndex = selectedEditionIndex.coerceIn(0, (editions.size - 1).coerceAtLeast(0)),
                notice = notice,
                loadingOnlineEdition = loadingOnline,
                isFavorite = favorite,
                hasPrevious = index > 0,
                hasNext = index >= 0 && index < structureTasks.lastIndex,
                error = null,
            )
        }
    }

    fun selectEdition(index: Int) {
        val detail = currentDetail ?: return
        val state = _state.value
        if (index !in state.editions.indices) return
        if (index < detail.solutions.size) {
            _state.update { it.copy(selectedEditionIndex = index, notice = null, loadingOnlineEdition = false) }
            return
        }
        val title = state.editions[index]
        val loadedIndex = detail.solutions.indexOfFirst { it.title == title }
        if (loadedIndex >= 0) {
            _state.update { it.copy(selectedEditionIndex = loadedIndex, notice = null, loadingOnlineEdition = false) }
            return
        }
        val task = currentTask ?: return
        val textbook = currentTextbook ?: return
        val source = currentSource ?: return
        _state.update { it.copy(selectedEditionIndex = index, notice = null, loadingOnlineEdition = true) }
        viewModelScope.launch {
            try {
                val full = taskRepository.fetchOnlineTask(source, textbook, task)
                if (currentTask?.id != task.id) return@launch
                currentDetail = full
                val targetIndex = full.solutions.indexOfFirst { it.title == title }.takeIf { it >= 0 } ?: 0
                val favorite = favoritesRepository.isTaskFavorite(task.id)
                publish(
                    task = task,
                    detail = full,
                    selectedEditionIndex = targetIndex,
                    notice = null,
                    loadingOnline = false,
                    favorite = favorite,
                )
            } catch (_: SourceException) {
                if (currentTask?.id != task.id) return@launch
                _state.update { it.copy(loadingOnlineEdition = false, notice = TaskNotice.ONLINE_ONLY) }
            }
        }
    }

    fun toggleFavorite() {
        val task = currentTask ?: return
        val textbook = currentTextbook ?: return
        viewModelScope.launch {
            if (favoritesRepository.isTaskFavorite(task.id)) {
                favoritesRepository.removeFavoriteTask(task.id)
                _state.update { it.copy(isFavorite = false) }
            } else {
                favoritesRepository.addFavoriteTask(textbook, task)
                _state.update { it.copy(isFavorite = true) }
                onCacheFavoriteTask(textbook, task)
            }
        }
    }

    fun goToPrevious() {
        val task = currentTask ?: return
        val index = structureTasks.indexOfFirst { it.id == task.id }
        if (index > 0) openTask(structureTasks[index - 1])
    }

    fun goToNext() {
        val task = currentTask ?: return
        val index = structureTasks.indexOfFirst { it.id == task.id }
        if (index in 0 until structureTasks.lastIndex) openTask(structureTasks[index + 1])
    }

    private fun openTask(task: TaskSummary) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            loadTask(task)
        }
    }

    fun retry() {
        val task = currentTask
        if (task != null) {
            openTask(task)
        } else {
            loadInitial()
        }
    }
}
