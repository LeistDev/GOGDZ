package io.github.leistdev.gogdz.ui.screens.grades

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
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun GradesScreen(
    container: AppContainer,
    sourceId: String,
    onBack: () -> Unit,
    onOpenSubject: (String, String) -> Unit,
) {
    val viewModel: GradesViewModel = viewModel(
        factory = remember(container, sourceId) {
            viewModelFactory { GradesViewModel(container.catalogRepository, container.sourceRegistry, sourceId) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    GradesContent(
        state = state,
        onBack = onBack,
        onRetry = viewModel::load,
        onOpenGrade = { grade -> onOpenSubject(sourceId, grade.id) },
    )
}

@Composable
fun GradesContent(
    state: GradesUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onOpenGrade: (io.github.leistdev.gogdz.domain.model.Grade) -> Unit,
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
                title = stringResource(R.string.grades_title),
                onBack = onBack,
            )
        }
        when {
            state.loading -> item { LoadingContent(Modifier.padding(12.dp)) }
            state.error != null -> item { ErrorState(message = state.error.text(), onRetry = onRetry) }
            else -> items(
                count = state.grades.size,
                key = { index -> state.grades[index].id },
                contentType = { "grade" },
            ) { index ->
                val grade = state.grades[index]
                OpenCodeCard(onClick = { onOpenGrade(grade) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppText(
                            text = grade.title,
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
