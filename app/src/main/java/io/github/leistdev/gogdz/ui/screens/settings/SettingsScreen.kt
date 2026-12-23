package io.github.leistdev.gogdz.ui.screens.settings

import android.text.format.Formatter
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.domain.model.ThemeMode
import io.github.leistdev.gogdz.domain.model.UiStyle
import io.github.leistdev.gogdz.ui.common.viewModelFactory
import io.github.leistdev.gogdz.ui.components.ScreenContentPadding
import io.github.leistdev.gogdz.ui.components.WearLazyColumn
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.ConfirmDialog
import io.github.leistdev.gogdz.ui.components.OpenCodeCard
import io.github.leistdev.gogdz.ui.components.OpenCodeChip
import io.github.leistdev.gogdz.ui.components.OpenCodeSwitch
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.components.SectionLabel
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = remember(container) {
            viewModelFactory {
                SettingsViewModel(
                    settingsRepository = container.settingsRepository,
                    cacheRepository = container.cacheRepository,
                    historyRepository = container.historyRepository,
                    downloadManager = container.offlineDownloadManager,
                )
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        onBack = onBack,
        onSetTheme = viewModel::setTheme,
        onSetUiStyle = viewModel::setUiStyle,
        onSetAutoDownload = viewModel::setAutoDownload,
        onSetMobileDownloads = viewModel::setAllowMobileDownloads,
        onClearCache = viewModel::clearCache,
        onClearHistory = viewModel::clearHistory,
        onOpenDownloads = onOpenDownloads,
        onOpenAbout = onOpenAbout,
    )
}

@Composable
fun SettingsContent(
    state: SettingsUiState,
    onBack: () -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetUiStyle: (UiStyle) -> Unit,
    onSetAutoDownload: (Boolean) -> Unit,
    onSetMobileDownloads: (Boolean) -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val context = LocalContext.current
    var confirmAction by remember { mutableStateOf<ConfirmAction?>(null) }

    confirmAction?.let { action ->
        ConfirmDialog(
            title = stringResource(
                when (action) {
                    ConfirmAction.CLEAR_CACHE -> R.string.settings_clear_cache_confirm
                    ConfirmAction.CLEAR_HISTORY -> R.string.settings_clear_history_confirm
                },
            ),
            confirmLabel = stringResource(R.string.common_clear),
            onConfirm = {
                confirmAction = null
                when (action) {
                    ConfirmAction.CLEAR_CACHE -> onClearCache()
                    ConfirmAction.CLEAR_HISTORY -> onClearHistory()
                }
            },
            onDismiss = { confirmAction = null },
        )
    }

    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.settings_title),
                onBack = onBack,
            )
        }

        state.notice?.let { notice ->
            item {
                AppText(
                    text = stringResource(
                        when (notice) {
                            SettingsNotice.CACHE_CLEARED -> R.string.settings_cache_cleared
                            SettingsNotice.HISTORY_CLEARED -> R.string.settings_history_cleared
                        },
                    ),
                    style = typography.meta,
                    color = colors.textAccent,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        item { SectionLabel(stringResource(R.string.settings_theme), Modifier.padding(horizontal = 4.dp)) }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OpenCodeChip(
                    text = stringResource(R.string.theme_system),
                    selected = state.settings.themeMode == ThemeMode.SYSTEM,
                    onClick = { onSetTheme(ThemeMode.SYSTEM) },
                )
                OpenCodeChip(
                    text = stringResource(R.string.theme_dark),
                    selected = state.settings.themeMode == ThemeMode.DARK,
                    onClick = { onSetTheme(ThemeMode.DARK) },
                )
                OpenCodeChip(
                    text = stringResource(R.string.theme_light),
                    selected = state.settings.themeMode == ThemeMode.LIGHT,
                    onClick = { onSetTheme(ThemeMode.LIGHT) },
                )
            }
        }

        item { SectionLabel(stringResource(R.string.settings_ui_style), Modifier.padding(horizontal = 4.dp)) }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OpenCodeChip(
                    text = stringResource(R.string.ui_style_opencode),
                    selected = state.settings.uiStyle == UiStyle.OPENCODE_V2,
                    onClick = { onSetUiStyle(UiStyle.OPENCODE_V2) },
                )
                OpenCodeChip(
                    text = stringResource(R.string.ui_style_legacy),
                    selected = state.settings.uiStyle == UiStyle.LEGACY,
                    onClick = { onSetUiStyle(UiStyle.LEGACY) },
                )
            }
        }

        item {
            SwitchRow(
                text = stringResource(R.string.settings_auto_download),
                checked = state.settings.autoDownloadFavoriteTextbooks,
                onCheckedChange = onSetAutoDownload,
            )
        }
        item {
            SwitchRow(
                text = stringResource(R.string.settings_mobile_downloads),
                checked = state.settings.allowMobileDownloads,
                onCheckedChange = onSetMobileDownloads,
            )
        }

        item {
            SettingsRow(
                text = stringResource(R.string.settings_downloaded_textbooks),
                onClick = onOpenDownloads,
            )
        }

        val cacheSize = Formatter.formatShortFileSize(context, state.cacheSizeBytes)
        item {
            SettingsRow(
                text = stringResource(R.string.settings_clear_cache),
                subtitle = stringResource(R.string.settings_cache_size, cacheSize),
                onClick = { confirmAction = ConfirmAction.CLEAR_CACHE },
            )
        }
        item {
            SettingsRow(
                text = stringResource(R.string.settings_clear_history),
                onClick = { confirmAction = ConfirmAction.CLEAR_HISTORY },
            )
        }
        item {
            SettingsRow(
                text = stringResource(R.string.settings_about),
                onClick = onOpenAbout,
            )
        }
    }
}

private enum class ConfirmAction { CLEAR_CACHE, CLEAR_HISTORY }

@Composable
private fun SwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    OpenCodeCard {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppText(
                text = text,
                style = OpenCodeTheme.typography.button,
                color = OpenCodeTheme.colors.heading,
                modifier = Modifier.weight(1f),
            )
            OpenCodeSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                contentDescription = text,
            )
        }
    }
}

@Composable
private fun SettingsRow(
    text: String,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    OpenCodeCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                AppText(text = text, style = typography.button, color = colors.heading)
                if (subtitle != null) {
                    AppText(text = subtitle, style = typography.meta, color = colors.textSecondary)
                }
            }
            Image(
                imageVector = OpenCodeIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(colors.textSecondary),
            )
        }
    }
}
