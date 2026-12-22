package io.github.leistdev.gogdz.ui.screens.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.domain.model.FavoriteTask
import io.github.leistdev.gogdz.domain.model.FavoriteTextbook
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.FavoritesRepository
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FavoritesUiState(
    val textbooks: List<FavoriteTextbook> = emptyList(),
    val tasks: List<FavoriteTask> = emptyList(),
    val offlineByTextbookId: Map<String, OfflineTextbook> = emptyMap(),
)

class FavoritesViewModel(
    private val favoritesRepository: FavoritesRepository,
    private val offlineRepository: OfflineRepository,
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    val state: StateFlow<FavoritesUiState> = combine(
        favoritesRepository.favoriteTextbooks,
        favoritesRepository.favoriteTasks,
        offlineRepository.offlineTextbooks,
    ) { textbooks, tasks, offline ->
        FavoritesUiState(
            textbooks = textbooks,
            tasks = tasks,
            offlineByTextbookId = offline.associateBy { it.textbook.id },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FavoritesUiState())

    private val _events = Channel<FavoritesEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun openTextbook(textbook: Textbook) {
        viewModelScope.launch {
            catalogRepository.saveTextbookSnapshot(textbook)
            _events.send(FavoritesEvent.OpenTextbook(textbook.id))
        }
    }

    fun openTask(item: FavoriteTask) {
        viewModelScope.launch {
            catalogRepository.saveTextbookSnapshot(item.textbook)
            _events.send(FavoritesEvent.OpenTask(item.textbookId, item.taskId))
        }
    }

    fun removeFavoriteTextbook(textbookId: String) {
        viewModelScope.launch {
            // Снятие звёздочки не удаляет скачанный учебник.
            favoritesRepository.removeFavoriteTextbook(textbookId)
        }
    }

    fun removeFavoriteTask(taskId: String) {
        viewModelScope.launch {
            favoritesRepository.removeFavoriteTask(taskId)
        }
    }

    sealed interface FavoritesEvent {
        data class OpenTextbook(val textbookId: String) : FavoritesEvent
        data class OpenTask(val textbookId: String, val taskId: String) : FavoritesEvent
    }
}
