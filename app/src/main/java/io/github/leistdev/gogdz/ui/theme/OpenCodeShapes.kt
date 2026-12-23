package io.github.leistdev.gogdz.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class SwitchKind { DESKTOP, LEGACY_PILL }

/**
 * Токены формы. OpenCode 2 повторяет радиусы Desktop 2.6.6 (4/6/8/10/12 px),
 * Legacy сохраняет прежние прямые углы и pill-переключатель.
 */
@Immutable
data class OpenCodeShapes(
    val card: Dp,
    val panel: Dp,
    val button: Dp,
    val input: Dp,
    val chip: Dp,
    val tab: Dp,
    val dialog: Dp,
    val image: Dp,
    val iconButton: Dp,
    val taskButton: Dp,
    val switchTrack: Dp,
    val switchThumb: Dp,
    val switchKind: SwitchKind,
)

val OpenCodeV2Shapes = OpenCodeShapes(
    card = 8.dp,
    panel = 10.dp,
    button = 6.dp,
    input = 6.dp,
    chip = 6.dp,
    tab = 6.dp,
    dialog = 12.dp,
    image = 6.dp,
    iconButton = 6.dp,
    taskButton = 6.dp,
    switchTrack = 6.dp,
    switchThumb = 3.dp,
    switchKind = SwitchKind.DESKTOP,
)

val LegacyShapes = OpenCodeShapes(
    card = 0.dp,
    panel = 0.dp,
    button = 0.dp,
    input = 0.dp,
    chip = 0.dp,
    tab = 0.dp,
    dialog = 0.dp,
    image = 0.dp,
    iconButton = 0.dp,
    taskButton = 0.dp,
    switchTrack = 0.dp,
    switchThumb = 0.dp,
    switchKind = SwitchKind.LEGACY_PILL,
)
