package io.github.leistdev.gogdz.ui.screens.textbooks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceRegistry
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.domain.repository.CatalogRepository
import io.github.leistdev.gogdz.domain.repository.FavoritesRepository
import io.github.leistdev.gogdz.domain.repository.OfflineDownloadScheduler
import io.github.leistdev.gogdz.domain.repository.OfflineRepository
import io.github.leistdev.gogdz.domain.repository.SettingsRepository
import io.github.leistdev.gogdz.ui.common.UiError
import io.github.leistdev.gogdz.ui.common.toUiError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TextbookItem(
    val textbook: Textbook,
    val isFavorite: Boolean,
    val offline: OfflineTextbook?,
)

data class TextbooksUiState(
    val loading: Boolean = true,
    val gradeTitle: String = "",
    val subjectTitle: String = "",
    val items: List<TextbookItem> = emptyList(),
    val error: UiError? = null,
)

class TextbooksViewModel(
    private val catalogRepository: CatalogRepository,
    registry: SourceRegistry,
    private val favoritesRepository: FavoritesRepository,
    private val offlineRepository: OfflineRepository,
    private val settingsRepository: SettingsRepository,
    private val downloadManager: OfflineDownloadScheduler,
    private val sourceId: String,
    private val gradeId: String,
    private val subjectId: String,
) : ViewModel() {

    private data class LoadState(
        val loading: Boolean = true,
        val gradeTitle: String = "",
        val subjectTitle: String = "",
        val books: List<Textbook> = emptyList(),
        val error: UiError? = null,
    )

    private val source: Source? = registry.sources().firstOrNull { it.id.value == sourceId }
    private val loadState = MutableStateFlow(LoadState())

    val state: StateFlow<TextbooksUiState> = combine(
        loadState,
        favoritesRepository.favoriteTextbookIds,
        offlineRepository.offlineTextbooks,
    ) { load, favoriteIds, offline ->
        TextbooksUiState(
            loading = load.loading,
            gradeTitle = load.gradeTitle,
            subjectTitle = load.subjectTitle,
            error = load.error,
            items = load.books.map { book ->
                TextbookItem(
                    textbook = book,
                    isFavorite = book.id in favoriteIds,
                    offline = offline.firstOrNull { it.textbook.id == book.id },
                )
            },
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TextbooksUiState())

    private val _events = Channel<TextbooksEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        load()
    }

    fun load() {
        val currentSource = source
        if (currentSource == null) {
            loadState.value = LoadState(loading = false, error = UiError.NOT_FOUND)
            return
        }
        viewModelScope.launch {
            loadState.value = LoadState(loading = true)
            loadState.value = try {
                val grade = catalogRepository.getGrades(currentSource).firstOrNull { it.id == gradeId }
                if (grade == null) {
                    LoadState(loading = false, error = UiError.NOT_FOUND)
                } else {
                    val subject = catalogRepository.getSubjects(currentSource, grade).firstOrNull { it.id == subjectId }
                    if (subject == null) {
                        LoadState(loading = false, error = UiError.NOT_FOUND)
                    } else {
                        LoadState(
                            loading = false,
                            gradeTitle = grade.title,
                            subjectTitle = subject.title,
                            books = catalogRepository.getTextbooks(currentSource, grade, subject),
                        )
                    }
                }
            } catch (e: SourceException) {
                LoadState(loading = false, error = e.toUiError())
            }
        }
    }

    fun openTextbook(textbook: Textbook) {
        viewModelScope.launch {
            catalogRepository.saveTextbookSnapshot(textbook)
            _events.send(TextbooksEvent.OpenTextbook(textbook.id))
        }
    }

    fun toggleFavorite(textbook: Textbook) {
        viewModelScope.launch {
            val favorite = favoritesRepository.isTextbookFavorite(textbook.id)
            if (favorite) {
                // Снятие звёздочки не удаляет скачанный учебник.
                favoritesRepository.removeFavoriteTextbook(textbook.id)
            } else {
                favoritesRepository.addFavoriteTextbook(textbook)
                if (settingsRepository.currentSettings().autoDownloadFavoriteTextbooks) {
                    downloadManager.requestDownload(textbook)
                }
            }
        }
    }

    sealed interface TextbooksEvent {
        data class OpenTextbook(val textbookId: String) : TextbooksEvent
    }
}
