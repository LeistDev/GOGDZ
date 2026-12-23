package io.github.leistdev.gogdz.ui.screens.task

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.domain.model.SolutionBlock
import io.github.leistdev.gogdz.ui.common.openExternalUrl
import io.github.leistdev.gogdz.ui.common.text
import io.github.leistdev.gogdz.ui.common.viewModelFactory
import io.github.leistdev.gogdz.ui.components.ScreenContentPadding
import io.github.leistdev.gogdz.ui.components.WearLazyColumn
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.ErrorState
import io.github.leistdev.gogdz.ui.components.HairlineDivider
import io.github.leistdev.gogdz.ui.components.LoadingContent
import io.github.leistdev.gogdz.ui.components.NetworkImage
import io.github.leistdev.gogdz.ui.components.OpenCodeButton
import io.github.leistdev.gogdz.ui.components.OpenCodeChip
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.components.SectionLabel
import io.github.leistdev.gogdz.ui.components.StarButton
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun TaskScreen(
    container: AppContainer,
    textbookId: String,
    taskId: String,
    onBack: () -> Unit,
) {
    val viewModel: TaskViewModel = viewModel(
        factory = remember(container, textbookId, taskId) {
            viewModelFactory {
                TaskViewModel(
                    catalogRepository = container.catalogRepository,
                    offlineRepository = container.offlineRepository,
                    taskRepository = container.taskRepository,
                    favoritesRepository = container.favoritesRepository,
                    historyRepository = container.historyRepository,
                    registry = container.sourceRegistry,
                    textbookId = textbookId,
                    taskId = taskId,
                    onCacheFavoriteTask = container::cacheFavoriteTaskInBackground,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    var viewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    val colors = OpenCodeTheme.colors

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        TaskContent(
            state = state,
            onBack = onBack,
            onRetry = viewModel::retry,
            onToggleFavorite = viewModel::toggleFavorite,
            onSelectEdition = viewModel::selectEdition,
            onOpenImage = { images, index -> viewer = images to index },
            onPrevious = viewModel::goToPrevious,
            onNext = viewModel::goToNext,
        )
        viewer?.let { (images, index) ->
            ImageViewer(
                images = images,
                initialIndex = index,
                onClose = { viewer = null },
            )
        }
    }
}

@Composable
fun TaskContent(
    state: TaskUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectEdition: (Int) -> Unit,
    onOpenImage: (List<String>, Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val detail = state.detail
    val selectedVariant = detail?.solutions?.getOrNull(state.selectedEditionIndex)
    val variantImages = selectedVariant?.blocks
        ?.filterIsInstance<SolutionBlock.Image>()
        ?.map { it.url }
        .orEmpty()

    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = state.task?.label?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.task_default_title),
                onBack = onBack,
                actions = {
                    if (detail != null) {
                        StarButton(isFavorite = state.isFavorite, onToggle = onToggleFavorite)
                    }
                },
            )
        }

        when {
            state.loading -> item { LoadingContent(Modifier.padding(horizontal = 4.dp, vertical = 12.dp)) }
            state.error != null -> item { ErrorState(message = state.error.text(), onRetry = onRetry) }
            detail != null -> {
                if (state.editions.size > 1) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.editions.forEachIndexed { index, title ->
                                OpenCodeChip(
                                    text = title,
                                    selected = index == state.selectedEditionIndex,
                                    onClick = { onSelectEdition(index) },
                                )
                            }
                        }
                    }
                }

                if (detail.condition.isNotBlank()) {
                    item { SectionLabel(stringResource(R.string.task_condition), Modifier.padding(horizontal = 4.dp)) }
                    item {
                        AppText(
                            text = detail.condition,
                            style = typography.bodyLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }

                item { SectionLabel(stringResource(R.string.task_solution), Modifier.padding(horizontal = 4.dp)) }
                when {
                    state.loadingOnlineEdition -> item {
                        LoadingContent(Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
                    }
                    state.notice == TaskNotice.ONLINE_ONLY -> item {
                        AppText(
                            text = stringResource(R.string.error_online_only),
                            style = typography.body,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    selectedVariant == null || selectedVariant.blocks.isEmpty() -> item {
                        AppText(
                            text = stringResource(R.string.error_no_solution),
                            style = typography.body,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    else -> items(
                        count = selectedVariant.blocks.size,
                        key = { blockIndex -> "${selectedVariant.id}:$blockIndex" },
                        contentType = { blockIndex ->
                            when (selectedVariant.blocks[blockIndex]) {
                                is SolutionBlock.Text -> "solution-text"
                                is SolutionBlock.Image -> "solution-image"
                            }
                        },
                    ) { blockIndex ->
                        when (val block = selectedVariant.blocks[blockIndex]) {
                            is SolutionBlock.Text -> AppText(
                                text = block.text,
                                style = typography.bodyLarge,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            is SolutionBlock.Image -> {
                                val imageIndex = selectedVariant.blocks
                                    .take(blockIndex)
                                    .count { it is SolutionBlock.Image }
                                NetworkImage(
                                    modelUrl = block.url,
                                    contentDescription = stringResource(
                                        R.string.task_image_description,
                                        imageIndex + 1,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(OpenCodeTheme.shapes.image))
                                        .border(1.dp, colors.border, RoundedCornerShape(OpenCodeTheme.shapes.image))
                                        .clickable { onOpenImage(variantImages, imageIndex) },
                                    contentScale = ContentScale.FillWidth,
                                )
                            }
                        }
                    }
                }

                item {
                    Column(Modifier.fillMaxWidth()) {
                        HairlineDivider(Modifier.padding(vertical = 6.dp))
                        SourceAttribution(
                            domain = state.sourceDomain.orEmpty(),
                            url = detail.sourceUrl,
                        )
                    }
                }

                if (state.hasPrevious) {
                    item {
                        OpenCodeButton(
                            text = stringResource(R.string.task_prev),
                            onClick = onPrevious,
                            primary = false,
                            icon = OpenCodeIcons.Back,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                if (state.hasNext) {
                    item {
                        OpenCodeButton(
                            text = stringResource(R.string.task_next),
                            onClick = onNext,
                            primary = false,
                            icon = OpenCodeIcons.ChevronRight,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceAttribution(
    domain: String,
    url: String,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AppText(
            text = stringResource(R.string.task_source, domain),
            style = typography.meta,
            color = colors.textAccent,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .background(if (pressed) colors.selected else Color.Transparent)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClick = { openExternalUrl(context, url) },
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = stringResource(R.string.task_open_original),
                style = typography.button,
                color = colors.link,
                modifier = Modifier.weight(1f),
            )
            Image(
                imageVector = OpenCodeIcons.ExternalLink,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(colors.link),
            )
        }
    }
}
