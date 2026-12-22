package io.github.leistdev.gogdz.ui.screens.subjects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.ui.common.UiError
import io.github.leistdev.gogdz.ui.common.toUiError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SubjectsUiState(
    val loading: Boolean = true,
    val gradeTitle: String = "",
    val subjects: List<Subject> = emptyList(),
    val error: UiError? = null,
)

class SubjectsViewModel(
    private val catalogRepository: CatalogRepository,
    registry: SourceRegistry,
    private val sourceId: String,
    private val gradeId: String,
) : ViewModel() {
    private val source: Source? = registry.sources().firstOrNull { it.id.value == sourceId }

    private val _state = MutableStateFlow(SubjectsUiState())
    val state: StateFlow<SubjectsUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        val currentSource = source
        if (currentSource == null) {
            _state.value = SubjectsUiState(loading = false, error = UiError.NOT_FOUND)
            return
        }
        viewModelScope.launch {
            _state.value = SubjectsUiState(loading = true)
            _state.value = try {
                val grade: Grade? = catalogRepository.getGrades(currentSource).firstOrNull { it.id == gradeId }
                if (grade == null) {
                    SubjectsUiState(loading = false, error = UiError.NOT_FOUND)
                } else {
                    SubjectsUiState(
                        loading = false,
                        gradeTitle = grade.title,
                        subjects = catalogRepository.getSubjects(currentSource, grade),
                    )
                }
            } catch (e: SourceException) {
                SubjectsUiState(loading = false, error = e.toUiError())
            }
        }
    }
}
