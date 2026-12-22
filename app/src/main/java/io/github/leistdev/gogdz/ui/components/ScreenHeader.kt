package io.github.leistdev.gogdz.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

/**
 * Компактная шапка экрана: назад слева, заголовок OpenMono regular, действия справа.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = OpenCodeTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            OpenCodeIconButton(
                icon = OpenCodeIcons.Back,
                contentDescription = stringResource(R.string.common_back),
                onClick = onBack,
            )
        } else {
            Spacer(Modifier.width(4.dp))
        }
        AppText(
            text = title,
            style = OpenCodeTheme.typography.title,
            color = colors.heading,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (onBack != null) 4.dp else 8.dp, end = 4.dp),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}
