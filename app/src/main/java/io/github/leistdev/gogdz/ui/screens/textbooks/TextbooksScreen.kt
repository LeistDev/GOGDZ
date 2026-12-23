package io.github.leistdev.gogdz.ui.screens.textbooks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.ui.common.text
import io.github.leistdev.gogdz.ui.common.viewModelFactory
import io.github.leistdev.gogdz.ui.components.ScreenContentPadding
import io.github.leistdev.gogdz.ui.components.WearLazyColumn
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.EmptyState
import io.github.leistdev.gogdz.ui.components.ErrorState
import io.github.leistdev.gogdz.ui.components.LoadingContent
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.components.SectionLabel
import io.github.leistdev.gogdz.ui.components.TextbookCard

@Composable
fun TextbooksScreen(
    container: AppContainer,
    sourceId: String,
    gradeId: String,
    subjectId: String,
    onBack: () -> Unit,
    onOpenTextbook: (String) -> Unit,
) {
    val viewModel: TextbooksViewModel = viewModel(
        factory = remember(container, sourceId, gradeId, subjectId) {
            viewModelFactory {
                TextbooksViewModel(
                    catalogRepository = container.catalogRepository,
                    registry = container.sourceRegistry,
                    favoritesRepository = container.favoritesRepository,
                    offlineRepository = container.offlineRepository,
                    settingsRepository = container.settingsRepository,
                    downloadManager = container.offlineDownloadManager,
                    sourceId = sourceId,
                    gradeId = gradeId,
                    subjectId = subjectId,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is TextbooksViewModel.TextbooksEvent.OpenTextbook -> onOpenTextbook(event.textbookId)
            }
        }
    }
    TextbooksContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onOpen = viewModel::openTextbook,
        onToggleFavorite = viewModel::toggleFavorite,
    )
}

@Composable
fun TextbooksContent(
    state: TextbooksUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (io.github.leistdev.gogdz.domain.model.Textbook) -> Unit,
    onToggleFavorite: (io.github.leistdev.gogdz.domain.model.Textbook) -> Unit,
) {
    val breadcrumb = stringResource(R.string.catalog_breadcrumb, state.subjectTitle, state.gradeTitle)
    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.textbooks_title),
                onBack = onBack,
            )
        }
        if (state.subjectTitle.isNotEmpty()) {
            item {
                AppText(
                    text = breadcrumb,
                    style = io.github.leistdev.gogdz.ui.theme.OpenCodeTheme.typography.meta,
                    color = io.github.leistdev.gogdz.ui.theme.OpenCodeTheme.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        when {
            state.loading -> item { LoadingContent(Modifier.padding(12.dp)) }
            state.error != null -> item { ErrorState(message = state.error.text(), onRetry = onRetry) }
            state.items.isEmpty() -> item { EmptyState(stringResource(R.string.textbooks_empty)) }
            else -> items(
                count = state.items.size,
                key = { index -> state.items[index].textbook.id },
                contentType = { "textbook" },
            ) { index ->
                val item = state.items[index]
                TextbookCard(
                    textbook = item.textbook,
                    isFavorite = item.isFavorite,
                    offline = item.offline,
                    onOpen = { onOpen(item.textbook) },
                    onToggleFavorite = { onToggleFavorite(item.textbook) },
                )
            }
        }
    }
}
