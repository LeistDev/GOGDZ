package io.github.leistdev.gogdz.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.domain.model.OfflineStatus
import io.github.leistdev.gogdz.domain.model.OfflineTextbook
import io.github.leistdev.gogdz.domain.model.Textbook
import io.github.leistdev.gogdz.ui.common.offlineStatusLabel
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

@Composable
fun TextbookCard(
    textbook: Textbook,
    isFavorite: Boolean,
    offline: OfflineTextbook?,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    OpenCodeCard(modifier = modifier, onClick = onOpen) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                AppText(
                    text = textbook.title,
                    style = typography.section,
                    color = colors.heading,
                    modifier = Modifier.weight(1f).padding(top = 4.dp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                StarButton(isFavorite = isFavorite, onToggle = onToggleFavorite)
            }
            Column(
                modifier = Modifier.padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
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
                if (offline != null) {
                    AppText(
                        text = offlineStatusLabel(offline),
                        style = typography.meta,
                        color = when (offline.status) {
                            OfflineStatus.DOWNLOADED -> colors.textAccent
                            OfflineStatus.ERROR -> colors.heading
                            else -> colors.textSecondary
                        },
                    )
                }
            }
        }
    }
}
