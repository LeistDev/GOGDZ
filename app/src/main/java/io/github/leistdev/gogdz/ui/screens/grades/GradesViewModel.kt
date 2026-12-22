package io.github.leistdev.gogdz.ui.screens.grades

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.ui.common.UiError
import io.github.leistdev.gogdz.ui.common.toUiError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class GradesUiState(
    val loading: Boolean = true,
    val grades: List<Grade> = emptyList(),
    val error: UiError? = null,
)

class GradesViewModel(
    private val catalogRepository: CatalogRepository,
    registry: SourceRegistry,
    sourceId: String,
) : ViewModel() {
    private val source: Source? = registry.sources().firstOrNull { it.id.value == sourceId }

    private val _state = MutableStateFlow(GradesUiState())
    val state: StateFlow<GradesUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val currentSource = source
        if (currentSource == null) {
            _state.value = GradesUiState(loading = false, error = UiError.NOT_FOUND)
            return
        }
        viewModelScope.launch {
            _state.value = GradesUiState(loading = true)
            _state.value = try {
                GradesUiState(loading = false, grades = catalogRepository.getGrades(currentSource))
            } catch (e: SourceException) {
                GradesUiState(loading = false, error = e.toUiError())
            }
        }
    }
}
