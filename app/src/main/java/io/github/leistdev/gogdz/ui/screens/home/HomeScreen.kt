package io.github.leistdev.gogdz.ui.screens.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.app.AppContainer
import io.github.leistdev.gogdz.domain.model.ContinueTarget
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.ui.common.viewModelFactory
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.OpenCodeCard
import io.github.leistdev.gogdz.ui.components.SectionLabel
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun HomeScreen(
    container: AppContainer,
    onOpenSource: (String) -> Unit,
    onOpenTextbook: (String) -> Unit,
    onOpenTask: (String, String) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val viewModel: HomeViewModel = viewModel(
        factory = remember(container) {
            viewModelFactory {
                HomeViewModel(container.sourceRegistry, container.historyRepository, container.catalogRepository)
            }
        },
    )
    val continueTarget by viewModel.continueTarget.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeViewModel.HomeEvent.OpenTarget -> {
                    val target = event.target
                    val taskId = target.taskId
                    if (taskId != null) {
                        onOpenTask(target.textbook.id, taskId)
                    } else {
                        onOpenTextbook(target.textbook.id)
                    }
                }
            }
        }
    }

    HomeContent(
        sources = viewModel.sources,
        continueTarget = continueTarget,
        onOpenSource = onOpenSource,
        onContinue = viewModel::continueClicked,
        onOpenFavorites = onOpenFavorites,
        onOpenSettings = onOpenSettings,
        onOpenAbout = onOpenAbout,
    )
}

@Composable
fun HomeContent(
    sources: List<Source>,
    continueTarget: ContinueTarget?,
    onOpenSource: (String) -> Unit,
    onContinue: (ContinueTarget) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    ScalingLazyColumn(
        state = rememberScalingLazyListState(),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column {
                AppText(text = stringResource(R.string.app_name), style = typography.display, color = colors.heading)
                Spacer(Modifier.height(2.dp))
                AppText(text = stringResource(R.string.home_choose), style = typography.body, color = colors.textSecondary)
            }
        }

        if (continueTarget != null) {
            item { SectionLabel(stringResource(R.string.home_continue)) }
            item {
                OpenCodeCard(onClick = { onContinue(continueTarget) }) {
                    Column(Modifier.padding(14.dp)) {
                        AppText(
                            text = continueTarget.textbook.title,
                            style = typography.section,
                            color = colors.heading,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        val subtitle = continueTarget.taskLabel
                            ?.let { stringResource(R.string.home_continue_task, it) }
                            ?: stringResource(R.string.home_continue_textbook)
                        AppText(text = subtitle, style = typography.meta, color = colors.textSecondary)
                    }
                }
            }
        }

        item { SectionLabel(stringResource(R.string.app_name)) }
        items(sources.size) { index ->
            val source = sources[index]
            OpenCodeCard(onClick = { onOpenSource(source.id.value) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        AppText(text = source.displayName, style = typography.section, color = colors.heading)
                        AppText(text = source.domain, style = typography.meta, color = colors.textSecondary)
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

        item {
            OpenCodeCard(onClick = onOpenFavorites) {
                HomeMenuRow(
                    text = stringResource(R.string.home_favorites),
                    icon = OpenCodeIcons.StarOutline,
                )
            }
        }

        item {
            OpenCodeCard(onClick = onOpenSettings) {
                HomeMenuRow(
                    text = stringResource(R.string.home_settings),
                    icon = OpenCodeIcons.Settings,
                )
            }
        }

        item {
            OpenCodeCard(onClick = onOpenAbout) {
                HomeMenuRow(
                    text = stringResource(R.string.home_about),
                    icon = OpenCodeIcons.Info,
                )
            }
        }

        item {
            AppText(
                text = stringResource(R.string.home_disclaimer),
                style = typography.body,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun HomeMenuRow(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    val colors = OpenCodeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(colors.textSecondary),
        )
        Spacer(Modifier.width(12.dp))
        AppText(
            text = text,
            style = OpenCodeTheme.typography.button,
            color = colors.heading,
            modifier = Modifier.weight(1f),
        )
        Image(
            imageVector = OpenCodeIcons.ChevronRight,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(colors.textSecondary),
        )
    }
}
