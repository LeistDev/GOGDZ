package io.github.leistdev.gogdz.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.leistdev.gogdz.R

val OpenMonoFamily = FontFamily(
    Font(R.font.open_mono_regular, FontWeight.Normal),
)

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
)

/**
 * Типографика OpenCode для круглого экрана Wear OS.
 * Заголовки — OpenMono 400 без жирности, основной текст — Inter 400.
 */
@Immutable
data class OpenCodeTypography(
    val display: TextStyle = TextStyle(
        fontFamily = OpenMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 26.sp,
    ),
    val title: TextStyle = TextStyle(
        fontFamily = OpenMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 22.sp,
    ),
    val section: TextStyle = TextStyle(
        fontFamily = OpenMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 20.sp,
    ),
    val label: TextStyle = TextStyle(
        fontFamily = OpenMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.08.em,
    ),
    val button: TextStyle = TextStyle(
        fontFamily = OpenMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    ),
    val bodyLarge: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    val body: TextStyle = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    val meta: TextStyle = TextStyle(
        fontFamily = OpenMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

val DefaultOpenCodeTypography = OpenCodeTypography()
