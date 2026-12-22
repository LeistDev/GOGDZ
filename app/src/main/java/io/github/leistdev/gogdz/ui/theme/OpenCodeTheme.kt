package io.github.leistdev.gogdz.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

val LocalOpenCodeColors = staticCompositionLocalOf { DarkOpenCodeColors }
val LocalOpenCodeTypography = staticCompositionLocalOf { DefaultOpenCodeTypography }

@Composable
fun OpenCodeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalOpenCodeColors provides if (darkTheme) DarkOpenCodeColors else LightOpenCodeColors,
        LocalOpenCodeTypography provides DefaultOpenCodeTypography,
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
}
