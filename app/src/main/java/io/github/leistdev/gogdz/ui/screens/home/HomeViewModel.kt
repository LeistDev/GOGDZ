package io.github.leistdev.gogdz.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.ContinueTarget
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.HistoryRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    registry: SourceRegistry,
    private val historyRepository: HistoryRepository,
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    val sources: List<Source> = registry.sources()

    val continueTarget: StateFlow<ContinueTarget?> = historyRepository.continueTarget
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun continueClicked(target: ContinueTarget) {
        viewModelScope.launch {
            catalogRepository.saveTextbookSnapshot(target.textbook)
            _events.send(HomeEvent.OpenTarget(target))
        }
    }

    sealed interface HomeEvent {
        data class OpenTarget(val target: ContinueTarget) : HomeEvent
    }
}
