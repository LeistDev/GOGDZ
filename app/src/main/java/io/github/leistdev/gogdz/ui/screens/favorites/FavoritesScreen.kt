package io.github.leistdev.gogdz.ui.screens.favorites

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.ui.common.viewModelFactory
import io.github.leistdev.gogdz.ui.components.ScreenContentPadding
import io.github.leistdev.gogdz.ui.components.WearLazyColumn
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.EmptyState
import io.github.leistdev.gogdz.ui.components.OpenCodeCard
import io.github.leistdev.gogdz.ui.components.OpenCodeChip
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.components.StarButton
import io.github.leistdev.gogdz.ui.components.TextbookCard
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

private enum class FavoritesTab { TEXTBOOKS, TASKS }

@Composable
fun FavoritesScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenTextbook: (String) -> Unit,
    onOpenTask: (String, String) -> Unit,
) {
    val viewModel: FavoritesViewModel = viewModel(
        factory = remember(container) {
            viewModelFactory {
                FavoritesViewModel(
                    favoritesRepository = container.favoritesRepository,
                    offlineRepository = container.offlineRepository,
                    catalogRepository = container.catalogRepository,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is FavoritesViewModel.FavoritesEvent.OpenTextbook -> onOpenTextbook(event.textbookId)
                is FavoritesViewModel.FavoritesEvent.OpenTask -> onOpenTask(event.textbookId, event.taskId)
            }
        }
    }
    FavoritesContent(
        state = state,
        onBack = onBack,
        onOpenTextbook = viewModel::openTextbook,
        onToggleTextbook = { viewModel.removeFavoriteTextbook(it.id) },
        onOpenTask = viewModel::openTask,
        onRemoveTask = { viewModel.removeFavoriteTask(it.taskId) },
    )
}

@Composable
fun FavoritesContent(
    state: FavoritesUiState,
    onBack: () -> Unit,
    onOpenTextbook: (io.github.leistdev.gogdz.domain.model.Textbook) -> Unit,
    onToggleTextbook: (io.github.leistdev.gogdz.domain.model.Textbook) -> Unit,
    onOpenTask: (io.github.leistdev.gogdz.domain.model.FavoriteTask) -> Unit,
    onRemoveTask: (io.github.leistdev.gogdz.domain.model.FavoriteTask) -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    var tab by remember { mutableStateOf(FavoritesTab.TEXTBOOKS) }

    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.favorites_title),
                onBack = onBack,
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OpenCodeChip(
                    text = stringResource(R.string.favorites_textbooks),
                    selected = tab == FavoritesTab.TEXTBOOKS,
                    onClick = { tab = FavoritesTab.TEXTBOOKS },
                )
                OpenCodeChip(
                    text = stringResource(R.string.favorites_tasks),
                    selected = tab == FavoritesTab.TASKS,
                    onClick = { tab = FavoritesTab.TASKS },
                )
            }
        }

        if (tab == FavoritesTab.TEXTBOOKS) {
            if (state.textbooks.isEmpty()) {
                item { EmptyState(stringResource(R.string.favorites_empty)) }
            } else {
                items(
                    count = state.textbooks.size,
                    key = { index -> state.textbooks[index].textbook.id },
                    contentType = { "favorite-textbook" },
                ) { index ->
                    val favorite = state.textbooks[index]
                    TextbookCard(
                        textbook = favorite.textbook,
                        isFavorite = true,
                        offline = state.offlineByTextbookId[favorite.textbook.id],
                        onOpen = { onOpenTextbook(favorite.textbook) },
                        onToggleFavorite = { onToggleTextbook(favorite.textbook) },
                    )
                }
            }
        } else {
            if (state.tasks.isEmpty()) {
                item { EmptyState(stringResource(R.string.favorites_empty)) }
            } else {
                items(
                    count = state.tasks.size,
                    key = { index -> state.tasks[index].taskId },
                    contentType = { "favorite-task" },
                ) { index ->
                    val favorite = state.tasks[index]
                    OpenCodeCard(onClick = { onOpenTask(favorite) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 0.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                AppText(
                                    text = stringResource(R.string.home_continue_task, favorite.taskLabel),
                                    style = typography.section,
                                    color = colors.heading,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                AppText(
                                    text = favorite.textbookTitle,
                                    style = typography.meta,
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StarButton(
                                isFavorite = true,
                                onToggle = { onRemoveTask(favorite) },
                            )
                        }
                    }
                }
            }
        }
    }
}
