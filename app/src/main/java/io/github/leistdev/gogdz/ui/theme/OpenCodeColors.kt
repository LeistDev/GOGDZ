package io.github.leistdev.gogdz.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Палитра OpenCode: одна серая шкала из 11 ступеней и единственный акцент — синий ссылки.
 * Экраны и компоненты используют только эти токены через OpenCodeTheme.colors.
 */
@Immutable
data class OpenCodeColors(
    val background: Color,
    val surface: Color,
    val surfaceMuted: Color,
    val selected: Color,
    val border: Color,
    val borderStrong: Color,
    val iconMuted: Color,
    val textSecondary: Color,
    val textPrimary: Color,
    val textAccent: Color,
    val heading: Color,
    val link: Color,
    val onLink: Color,
)

val LightOpenCodeColors = OpenCodeColors(
    background = Color(0xFFFBFBFB),
    surface = Color(0xFFFFFFFF),
    surfaceMuted = Color(0xFFF5F5F5),
    selected = Color(0xFFEEEEEE),
    border = Color(0xFFE0E0E0),
    borderStrong = Color(0xFFD2D2D2),
    iconMuted = Color(0xFF888888),
    textSecondary = Color(0xFF6B6B6B),
    textPrimary = Color(0xFF5C5C5C),
    textAccent = Color(0xFF3A3A3A),
    heading = Color(0xFF161616),
    link = Color(0xFF3B5CF6),
    onLink = Color(0xFFFFFFFF),
)

val DarkOpenCodeColors = OpenCodeColors(
    background = Color(0xFF0C0C0C),
    surface = Color(0xFF161616),
    surfaceMuted = Color(0xFF1A1A1A),
    selected = Color(0xFF242424),
    border = Color(0xFF2E2E2E),
    borderStrong = Color(0xFF4B4B4B),
    iconMuted = Color(0xFF6A6A6A),
    textSecondary = Color(0xFF8F8F8F),
    textPrimary = Color(0xFFAEAEAE),
    textAccent = Color(0xFFDBDBDB),
    heading = Color(0xFFFAFAFA),
    link = Color(0xFF6B8FFF),
    onLink = Color(0xFFFFFFFF),
)
