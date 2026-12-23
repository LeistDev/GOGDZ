package io.github.leistdev.gogdz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.foundation.LocalSwipeToDismissBackgroundScrimColor
import androidx.wear.compose.foundation.LocalSwipeToDismissContentScrimColor
import io.github.leistdev.gogdz.app.navigation.GogdzNavHost
import io.github.leistdev.gogdz.domain.model.AppSettings
import io.github.leistdev.gogdz.domain.model.ThemeMode
import io.github.leistdev.gogdz.ui.theme.OpenCodeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as GogdzApp).container
        setContent {
            val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings(),
            )
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            OpenCodeTheme(darkTheme = darkTheme, uiStyle = settings.uiStyle) {
                val colors = OpenCodeTheme.colors
                // Фон и scrim свайп-навигации Wear по умолчанию чёрные; подменяем на фон темы OpenCode.
                CompositionLocalProvider(
                    LocalSwipeToDismissBackgroundScrimColor provides colors.background,
                    LocalSwipeToDismissContentScrimColor provides colors.background,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.background),
                    ) {
                        GogdzNavHost(container = container)
                    }
                }
            }
        }
    }
}
