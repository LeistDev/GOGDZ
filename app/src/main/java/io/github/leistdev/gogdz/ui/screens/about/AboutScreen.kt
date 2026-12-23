package io.github.leistdev.gogdz.ui.screens.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.leistdev.gogdz.BuildConfig
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.domain.model.Source
import io.github.leistdev.gogdz.ui.common.openExternalUrl
import io.github.leistdev.gogdz.ui.components.ScreenContentPadding
import io.github.leistdev.gogdz.ui.components.WearLazyColumn
import io.github.leistdev.gogdz.ui.components.AppText
import io.github.leistdev.gogdz.ui.components.HairlineDivider
import io.github.leistdev.gogdz.ui.components.ScreenHeader
import io.github.leistdev.gogdz.ui.components.SectionLabel
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

private const val GITHUB_REPO_URL = "https://github.com/LeistDev/GOGDZ"
private const val LICENSE_URL = "https://github.com/LeistDev/GOGDZ/blob/main/LICENSE"

@Composable
fun AboutScreen(
    sources: List<Source>,
    onBack: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val context = LocalContext.current
    WearLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = ScreenContentPadding,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.about_title),
                onBack = onBack,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                AppText(text = stringResource(R.string.app_name), style = typography.display, color = colors.heading)
                AppText(
                    text = stringResource(R.string.about_description),
                    style = typography.body,
                    color = colors.textSecondary,
                )
                AppText(
                    text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = typography.meta,
                    color = colors.textSecondary,
                )
            }
        }
        item {
            AppText(
                text = stringResource(R.string.about_disclaimer),
                style = typography.body,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item { HairlineDivider(Modifier.padding(vertical = 4.dp)) }
        item { SectionLabel(stringResource(R.string.about_sources_title), Modifier.padding(horizontal = 4.dp)) }
        items(
            count = sources.size,
            key = { index -> sources[index].id.value },
            contentType = { "source" },
        ) { index ->
            val source = sources[index]
            AppText(
                text = stringResource(R.string.about_source_item, source.domain, source.displayName),
                style = typography.body,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item {
            AppText(
                text = stringResource(R.string.about_fonts),
                style = typography.body,
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
        item {
            AboutLink(text = stringResource(R.string.about_license)) {
                openExternalUrl(context, LICENSE_URL)
            }
        }
        item {
            AboutLink(text = stringResource(R.string.about_repo)) {
                openExternalUrl(context, GITHUB_REPO_URL)
            }
        }
    }
}

@Composable
private fun AboutLink(
    text: String,
    onClick: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(if (pressed) colors.selected else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppText(
            text = text,
            style = OpenCodeTheme.typography.button,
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
