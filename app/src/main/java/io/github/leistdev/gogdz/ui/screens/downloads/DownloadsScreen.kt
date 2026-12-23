package io.github.leistdev.gogdz.ui.screens.downloads

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.ui.common.viewModelFactory
import io.github.leistdev.gogdz.ui.components.ScreenContentPadding
import io.github.leistdev.gogdz.ui.components.WearLazyColumn
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.ConfirmDialog
import io.github.leistdev.gogdz.ui.components.EmptyState
import io.github.leistdev.gogdz.ui.components.OpenCodeButton
import io.github.leistdev.gogdz.ui.components.OpenCodeCard
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun DownloadedTextbooksScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val viewModel: DownloadsViewModel = viewModel(
        factory = remember(container) {
            viewModelFactory {
                DownloadsViewModel(container.offlineRepository, container.offlineDownloadManager)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    DownloadsContent(
        state = state,
        onBack = onBack,
        onDelete = viewModel::delete,
        onClearAll = viewModel::clearAll,
    )
}

@Composable
fun DownloadsContent(
    state: DownloadsUiState,
    onBack: () -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    pendingDeleteId?.let { id ->
        ConfirmDialog(
            title = stringResource(R.string.offline_delete_confirm),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                pendingDeleteId = null
                onDelete(id)
            },
            onDismiss = { pendingDeleteId = null },
        )
    }
    if (confirmClearAll) {
        ConfirmDialog(
            title = stringResource(R.string.offline_delete_all_confirm),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                confirmClearAll = false
                onClearAll()
            },
            onDismiss = { confirmClearAll = false },
        )
    }

    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.downloads_title),
                onBack = onBack,
            )
        }
        if (state.items.isEmpty()) {
            item { EmptyState(stringResource(R.string.downloads_empty)) }
        } else {
            items(
                count = state.items.size,
                key = { index -> state.items[index].textbook.id },
                contentType = { "downloaded-textbook" },
            ) { index ->
                val item = state.items[index]
                DownloadedBookCard(
                    item = item,
                    onDeleteRequest = { pendingDeleteId = item.textbook.id },
                )
            }
            item {
                OpenCodeButton(
                    text = stringResource(R.string.downloads_clear_all),
                    onClick = { confirmClearAll = true },
                    primary = false,
                    icon = OpenCodeIcons.Delete,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun DownloadedBookCard(
    item: OfflineTextbook,
    onDeleteRequest: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val context = LocalContext.current
    val textbook = item.textbook
    OpenCodeCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppText(text = textbook.title, style = typography.section, color = colors.heading)
            val gradeTitle = stringResource(R.string.grades_grade, textbook.gradeNumber)
            AppText(
                text = stringResource(R.string.catalog_breadcrumb, textbook.subjectTitle, gradeTitle),
                style = typography.meta,
                color = colors.textSecondary,
            )
            if (textbook.authors.isNotEmpty()) {
                AppText(
                    text = stringResource(R.string.meta_authors, textbook.authors.joinToString(", ")),
                    style = typography.meta,
                    color = colors.textSecondary,
                )
            }
            textbook.year?.let {
                AppText(stringResource(R.string.meta_year, it), typography.meta, colors.textSecondary)
            }
            AppText(
                text = stringResource(R.string.offline_size, Formatter.formatShortFileSize(context, item.bytes)),
                style = typography.meta,
                color = colors.textSecondary,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 4.dp))
            OpenCodeButton(
                text = stringResource(R.string.downloads_delete),
                onClick = onDeleteRequest,
                primary = false,
                icon = OpenCodeIcons.Delete,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
