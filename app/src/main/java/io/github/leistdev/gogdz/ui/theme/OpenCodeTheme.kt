package io.github.leistdev.gogdz.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.leistdev.gogdz.domain.model.UiStyle

val LocalOpenCodeColors = staticCompositionLocalOf { OpenCodeV2DarkColors }
val LocalOpenCodeTypography = staticCompositionLocalOf { DefaultOpenCodeTypography }
val LocalOpenCodeShapes = staticCompositionLocalOf { OpenCodeV2Shapes }
val LocalOpenCodeUiStyle = staticCompositionLocalOf { UiStyle.OPENCODE_V2 }

@Composable
fun OpenCodeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    uiStyle: UiStyle = UiStyle.OPENCODE_V2,
    content: @Composable () -> Unit,
) {
    val colors = when (uiStyle) {
        UiStyle.OPENCODE_V2 -> if (darkTheme) OpenCodeV2DarkColors else OpenCodeV2LightColors
        UiStyle.LEGACY -> if (darkTheme) LegacyDarkColors else LegacyLightColors
    }
    val shapes = when (uiStyle) {
        UiStyle.OPENCODE_V2 -> OpenCodeV2Shapes
        UiStyle.LEGACY -> LegacyShapes
    }
    CompositionLocalProvider(
        LocalOpenCodeColors provides colors,
        LocalOpenCodeTypography provides DefaultOpenCodeTypography,
        LocalOpenCodeShapes provides shapes,
        LocalOpenCodeUiStyle provides uiStyle,
        content = content,
    )
}

object OpenCodeTheme {
    val colors: OpenCodeColors
        @Composable
        @ReadOnlyComposable
        get() = LocalOpenCodeColors.current

    val typography: OpenCodeTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalOpenCodeTypography.current

    val shapes: OpenCodeShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalOpenCodeShapes.current

    val uiStyle: UiStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalOpenCodeUiStyle.current
}
