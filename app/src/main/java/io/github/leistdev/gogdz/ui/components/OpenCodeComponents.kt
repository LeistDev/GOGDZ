package io.github.leistdev.gogdz.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.data.local.offline.OfflineFileStore
import io.github.leistdev.gogdz.domain.model.UiStyle
import io.github.leistdev.gogdz.ui.theme.OpenCodeIcons
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme
import io.github.leistdev.gogdz.ui.theme.SwitchKind

@Composable
fun AppText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.copy(color = color, textAlign = textAlign ?: style.textAlign),
        maxLines = maxLines,
        overflow = overflow,
    )
}

@Composable
fun OpenCodeButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val shape = RoundedCornerShape(OpenCodeTheme.shapes.button)
    val legacy = OpenCodeTheme.uiStyle == UiStyle.LEGACY
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val background = when {
        !enabled -> colors.surfaceMuted
        primary -> if (pressed) colors.textAccent else colors.heading
        pressed -> colors.selected
        legacy -> colors.surface
        else -> colors.surfaceRaised
    }
    val contentColor = when {
        !enabled -> colors.iconMuted
        primary -> colors.background
        else -> colors.heading
    }
    val base = modifier
        .heightIn(min = 48.dp)
        .clip(shape)
        .background(background)
        .then(
            if (primary) Modifier else Modifier.border(1.dp, colors.border, shape),
        )
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = Role.Button,
            onClick = onClick,
        )
        .padding(horizontal = 10.dp, vertical = 12.dp)
    Row(
        modifier = base,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Image(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                colorFilter = ColorFilter.tint(contentColor),
            )
            if (text.isNotEmpty()) Spacer(Modifier.width(4.dp))
        }
        if (text.isNotEmpty()) {
            AppText(text = text, style = typography.button, color = contentColor)
        }
    }
}

@Composable
fun OpenCodeIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color? = null,
) {
    val colors = OpenCodeTheme.colors
    val shape = RoundedCornerShape(OpenCodeTheme.shapes.iconButton)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .background(if (pressed) colors.pressedOverlay else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(tint ?: if (enabled) colors.iconBase else colors.iconMuted),
        )
    }
}

@Composable
fun StarButton(
    isFavorite: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OpenCodeTheme.colors
    OpenCodeIconButton(
        icon = if (isFavorite) OpenCodeIcons.StarFilled else OpenCodeIcons.StarOutline,
        contentDescription = stringResource(if (isFavorite) R.string.favorite_remove else R.string.favorite_add),
        onClick = onToggle,
        modifier = modifier,
        tint = if (isFavorite) colors.heading else colors.textSecondary,
    )
}

@Composable
fun OpenCodeCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val shape = RoundedCornerShape(OpenCodeTheme.shapes.card)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val clickableModifier = if (onClick != null) {
        Modifier
            .background(if (pressed) colors.pressedOverlay else Color.Transparent)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .then(clickableModifier),
        content = content,
    )
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(OpenCodeTheme.colors.borderMuted),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    AppText(
        text = text,
        style = OpenCodeTheme.typography.label,
        color = OpenCodeTheme.colors.textSecondary,
        modifier = modifier,
    )
}

@Composable
fun LoadingContent(modifier: Modifier = Modifier) {
    AppText(
        text = stringResource(R.string.common_loading),
        style = OpenCodeTheme.typography.body,
        color = OpenCodeTheme.colors.textSecondary,
        modifier = modifier,
    )
}

@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = text,
            style = OpenCodeTheme.typography.body,
            color = OpenCodeTheme.colors.textSecondary,
        )
    }
}

@Composable
fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AppText(
            text = message,
            style = OpenCodeTheme.typography.body,
            color = OpenCodeTheme.colors.heading,
        )
        OpenCodeButton(
            text = stringResource(R.string.common_retry),
            onClick = onRetry,
            primary = false,
            icon = OpenCodeIcons.Refresh,
        )
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = OpenCodeTheme.colors
    val shape = RoundedCornerShape(OpenCodeTheme.shapes.dialog)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.dp, colors.borderStrong, shape)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppText(text = title, style = OpenCodeTheme.typography.button, color = colors.heading)
                OpenCodeButton(
                    text = confirmLabel,
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                )
                OpenCodeButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    primary = false,
                )
            }
        }
    }
}

@Composable
fun OpenCodeSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val colors = OpenCodeTheme.colors
    val shapes = OpenCodeTheme.shapes
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        if (shapes.switchKind == SwitchKind.LEGACY_PILL) {
            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 24.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (checked) colors.switchOnTrack else colors.switchOffTrack),
            ) {
                Box(
                    modifier = Modifier
                        .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(3.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (checked) colors.switchOnThumb else colors.switchOffThumb),
                )
            }
        } else {
            val trackShape = RoundedCornerShape(shapes.switchTrack)
            val thumbShape = RoundedCornerShape(shapes.switchThumb)
            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 24.dp)
                    .clip(trackShape)
                    .background(if (checked) colors.switchOnTrack else colors.switchOffTrack)
                    .border(1.dp, colors.switchOutline, trackShape),
            ) {
                Box(
                    modifier = Modifier
                        .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(3.dp)
                        .size(18.dp)
                        .clip(thumbShape)
                        .background(if (checked) colors.switchOnThumb else colors.switchOffThumb),
                )
            }
        }
    }
}

@Composable
fun OpenCodeChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OpenCodeTheme.colors
    val legacy = OpenCodeTheme.uiStyle == UiStyle.LEGACY
    val shape = if (legacy) RoundedCornerShape(50) else RoundedCornerShape(OpenCodeTheme.shapes.chip)
    val borderColor = if (legacy && selected) colors.link else colors.border
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(if (selected) colors.selected else colors.surface)
            .border(1.dp, borderColor, shape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        AppText(
            text = text,
            style = OpenCodeTheme.typography.button,
            color = if (selected) colors.heading else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun OpenCodeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Search,
) {
    val colors = OpenCodeTheme.colors
    val typography = OpenCodeTheme.typography
    val legacy = OpenCodeTheme.uiStyle == UiStyle.LEGACY
    val shape = RoundedCornerShape(OpenCodeTheme.shapes.input)
    val focusManager = LocalFocusManager.current
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(colors.surfaceMuted)
            .border(1.dp, if (focused && !legacy) colors.focus else colors.border, shape)
            .padding(horizontal = 12.dp, vertical = 13.dp),
        interactionSource = interaction,
        textStyle = typography.body.copy(color = colors.heading),
        singleLine = true,
        cursorBrush = SolidColor(colors.focus),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { focusManager.clearFocus() },
            onSearch = { focusManager.clearFocus() },
            onGo = { focusManager.clearFocus() },
            onSend = { focusManager.clearFocus() },
        ),
        decorationBox = { innerTextField ->
            Box(contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) {
                    AppText(
                        text = placeholder,
                        style = typography.body,
                        color = colors.textSecondary,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
fun NetworkImage(
    modelUrl: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.FillWidth,
) {
    val localFile = remember(modelUrl) {
        OfflineFileStore.fileFromLocalUri(modelUrl)?.takeIf { it.exists() }
    }
    val model: Any = localFile ?: modelUrl
    AsyncImage(
        model = model,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
    )
}
