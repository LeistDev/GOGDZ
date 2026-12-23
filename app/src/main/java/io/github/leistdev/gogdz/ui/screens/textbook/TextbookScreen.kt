package io.github.leistdev.gogdz.ui.screens.textbook

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.TaskSummary
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.ui.common.text
import io.github.leistdev.gogdz.ui.common.viewModelFactory
import io.github.leistdev.gogdz.ui.components.ScreenContentPadding
import io.github.leistdev.gogdz.ui.components.WearLazyColumn
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.ConfirmDialog
import io.github.leistdev.gogdz.ui.components.ErrorState
import io.github.leistdev.gogdz.ui.components.LoadingContent
import io.github.leistdev.gogdz.ui.components.OpenCodeButton
import io.github.leistdev.gogdz.ui.components.OpenCodeCard
import io.github.leistdev.gogdz.ui.components.OpenCodeIconButton
import io.github.leistdev.gogdz.ui.components.OpenCodeTextField
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.components.SectionLabel
import io.github.leistdev.gogdz.ui.components.StarButton
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun TextbookScreen(
    container: AppContainer,
    textbookId: String,
    onBack: () -> Unit,
    onOpenTask: (String, String) -> Unit,
) {
    val viewModel: TextbookViewModel = viewModel(
        factory = remember(container, textbookId) {
            viewModelFactory {
                TextbookViewModel(
                    catalogRepository = container.catalogRepository,
                    registry = container.sourceRegistry,
                    favoritesRepository = container.favoritesRepository,
                    offlineRepository = container.offlineRepository,
                    settingsRepository = container.settingsRepository,
                    historyRepository = container.historyRepository,
                    downloadManager = container.offlineDownloadManager,
                    textbookId = textbookId,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        // Загрузка стартует даже при отказе в уведомлениях: foreground-загрузка продолжится.
        viewModel.requestDownload()
    }

    TextbookContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onToggleFavorite = viewModel::toggleFavorite,
        onFilterChange = viewModel::onFilterChange,
        onOpenTask = { task -> onOpenTask(textbookId, task.id) },
        onDownload = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                viewModel.requestDownload()
            }
        },
        onRetryDownload = viewModel::retryDownload,
        onCancelDownload = viewModel::cancelDownload,
        onDeleteDownload = viewModel::deleteDownload,
    )
}

@Composable
fun TextbookContent(
    state: TextbookUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit,
    onFilterChange: (String) -> Unit,
    onOpenTask: (TaskSummary) -> Unit,
    onDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onDeleteDownload: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.offline_delete_confirm),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                showDeleteConfirm = false
                onDeleteDownload()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.textbook_title),
                onBack = onBack,
            )
        }

        val textbook = state.textbook
        if (textbook != null) {
            item {
                TextbookMeta(
                    textbook = textbook,
                    sourceDomain = state.sourceDomain,
                    isFavorite = state.isFavorite,
                    onToggleFavorite = onToggleFavorite,
                )
            }
            if (!state.loading && state.error == null && state.totalTasks > 0) {
                item {
                    OfflineControl(
                        offline = state.offline,
                        onDownload = onDownload,
                        onRetry = onRetryDownload,
                        onCancel = onCancelDownload,
                        onDeleteRequest = { showDeleteConfirm = true },
                    )
                }
                item { SectionLabel(pluralStringResource(R.plurals.tasks_total, state.totalTasks, state.totalTasks)) }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OpenCodeTextField(
                            value = state.filterQuery,
                            onValueChange = onFilterChange,
                            placeholder = stringResource(R.string.filter_hint),
                            modifier = Modifier.weight(1f),
                        )
                        if (state.filterQuery.isNotEmpty()) {
                            OpenCodeIconButton(
                                icon = OpenCodeIcons.Close,
                                contentDescription = stringResource(R.string.filter_clear),
                                onClick = { onFilterChange("") },
                            )
                        }
                    }
                }
            }
        }

        when {
            state.loading -> item { LoadingContent(Modifier.padding(12.dp)) }
            state.error != null -> item { ErrorState(message = state.error.text(), onRetry = onRetry) }
            textbook != null && !state.loading && !state.hasTaskRows -> item {
                val message = if (state.totalTasks == 0 && state.filterQuery.isBlank()) {
                    stringResource(R.string.textbook_no_tasks)
                } else {
                    stringResource(R.string.textbook_nothing_found)
                }
                AppText(
                    text = message,
                    style = typography.body,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                )
            }
            else -> items(
                count = state.blocks.size,
                key = { index -> state.blocks[index].key },
                contentType = { index ->
                    when (state.blocks[index]) {
                        is TextbookBlock.Header -> "header"
                        is TextbookBlock.TaskRow -> "row"
                    }
                },
            ) { index ->
                when (val block = state.blocks[index]) {
                    is TextbookBlock.Header -> AppText(
                        text = block.title,
                        style = if (block.level == 0) typography.section else typography.button,
                        color = if (block.level == 0) colors.heading else colors.textSecondary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 2.dp),
                    )
                    is TextbookBlock.TaskRow -> TaskRow(
                        tasks = block.tasks,
                        onOpenTask = onOpenTask,
                    )
                }
            }
        }
    }
}

@Composable
private fun TextbookMeta(
    textbook: Textbook,
    sourceDomain: String?,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            AppText(
                text = textbook.title,
                style = typography.section,
                color = colors.heading,
                modifier = Modifier.weight(1f).padding(start = 4.dp, top = 10.dp),
            )
            StarButton(isFavorite = isFavorite, onToggle = onToggleFavorite)
        }
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (textbook.authors.isNotEmpty()) {
                AppText(
                    text = stringResource(R.string.meta_authors, textbook.authors.joinToString(", ")),
                    style = typography.body,
                    color = colors.textSecondary,
                )
            }
            textbook.year?.let {
                AppText(stringResource(R.string.meta_year, it), typography.meta, colors.textSecondary)
            }
            textbook.bookType?.let {
                AppText(stringResource(R.string.meta_type, it), typography.meta, colors.textSecondary)
            }
            textbook.part?.let {
                AppText(stringResource(R.string.meta_part, it), typography.meta, colors.textSecondary)
            }
            textbook.publisher?.let {
                AppText(stringResource(R.string.meta_publisher, it), typography.meta, colors.textSecondary)
            }
            textbook.series?.let {
                AppText(stringResource(R.string.meta_series, it), typography.meta, colors.textSecondary)
            }
            if (sourceDomain != null) {
                AppText(
                    text = stringResource(R.string.task_source, sourceDomain),
                    style = typography.meta,
                    color = colors.textAccent,
                )
            }
        }
    }
}

@Composable
private fun OfflineControl(
    offline: OfflineTextbook?,
    onDownload: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDeleteRequest: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val context = LocalContext.current
    when {
        offline == null -> {
            OpenCodeButton(
                text = stringResource(R.string.offline_download),
                onClick = onDownload,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        offline.status == OfflineStatus.WAITING_NETWORK -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.offline_waiting),
                    style = typography.body,
                    color = colors.textSecondary,
                )
                OpenCodeButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onCancel,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        offline.status == OfflineStatus.DOWNLOADING -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = if (offline.totalTasks > 0) {
                        stringResource(R.string.offline_downloading) + " " +
                            stringResource(R.string.offline_progress, offline.doneTasks, offline.totalTasks)
                    } else {
                        stringResource(R.string.offline_downloading)
                    },
                    style = typography.body,
                    color = colors.textSecondary,
                )
                if (offline.progress > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                            .background(colors.border),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(offline.progress.coerceIn(0.01f, 1f))
                                .height(4.dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
                                .background(colors.heading),
                        )
                    }
                }
                OpenCodeButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onCancel,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        offline.status == OfflineStatus.DOWNLOADED -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.offline_done),
                    style = typography.body,
                    color = colors.textAccent,
                )
                AppText(
                    text = stringResource(R.string.offline_size, Formatter.formatShortFileSize(context, offline.bytes)),
                    style = typography.meta,
                    color = colors.textSecondary,
                )
                OpenCodeButton(
                    text = stringResource(R.string.offline_delete),
                    onClick = onDeleteRequest,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppText(
                    text = stringResource(R.string.offline_error),
                    style = typography.body,
                    color = colors.heading,
                )
                offline.error?.let { message ->
                    AppText(
                        text = message,
                        style = typography.meta,
                        color = colors.textSecondary,
                    )
                }
                OpenCodeButton(
                    text = stringResource(R.string.common_retry),
                    onClick = onRetry,
                    icon = OpenCodeIcons.Refresh,
                    modifier = Modifier.fillMaxWidth(),
                )
                OpenCodeButton(
                    text = stringResource(R.string.common_delete),
                    onClick = onDeleteRequest,
                    primary = false,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun TaskRow(
    tasks: List<TaskSummary>,
    onOpenTask: (TaskSummary) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (task in tasks) {
            OpenCodeCard(
                modifier = Modifier.weight(1f),
                onClick = { onOpenTask(task) },
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppText(
                        text = task.label,
                        style = OpenCodeTheme.typography.button,
                        color = OpenCodeTheme.colors.heading,
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        if (tasks.size == 1) {
            Spacer(Modifier.weight(1f))
        }
    }
}
