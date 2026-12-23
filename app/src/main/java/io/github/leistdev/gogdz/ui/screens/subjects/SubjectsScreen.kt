package io.github.leistdev.gogdz.ui.screens.subjects

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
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
import io.github.leistdev.gogdz.ui.components.ErrorState
import io.github.leistdev.gogdz.ui.components.LoadingContent
import io.github.leistdev.gogdz.ui.components.OpenCodeCard
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.components.SectionLabel
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun SubjectsScreen(
    container: AppContainer,
    sourceId: String,
    gradeId: String,
    onBack: () -> Unit,
    onOpenTextbooks: (String, String, String) -> Unit,
) {
    val viewModel: SubjectsViewModel = viewModel(
        factory = remember(container, sourceId, gradeId) {
            viewModelFactory {
                SubjectsViewModel(container.catalogRepository, container.sourceRegistry, sourceId, gradeId)
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SubjectsContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onOpenSubject = { subject -> onOpenTextbooks(sourceId, gradeId, subject.id) },
    )
}

@Composable
fun SubjectsContent(
    state: SubjectsUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenSubject: (io.github.leistdev.gogdz.domain.model.Subject) -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.subjects_title),
                onBack = onBack,
            )
        }
        if (state.gradeTitle.isNotEmpty()) {
            item {
                AppText(
                    text = state.gradeTitle,
                    style = io.github.leistdev.gogdz.ui.theme.OpenCodeTheme.typography.meta,
                    color = io.github.leistdev.gogdz.ui.theme.OpenCodeTheme.colors.textSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
        when {
            state.loading -> item { LoadingContent(Modifier.padding(12.dp)) }
            state.error != null -> item { ErrorState(message = state.error.text(), onRetry = onRetry) }
            else -> items(
                count = state.subjects.size,
                key = { index -> state.subjects[index].id },
                contentType = { "subject" },
            ) { index ->
                val subject = state.subjects[index]
                OpenCodeCard(onClick = { onOpenSubject(subject) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = subject.title,
                            style = typography.section,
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
            }
        }
    }
}
