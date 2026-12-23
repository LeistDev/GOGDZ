package io.github.leistdev.gogdz.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.leistdev.gogdz.domain.model.AppSettings
import io.github.leistdev.gogdz.domain.model.ThemeMode
import io.github.leistdev.gogdz.domain.model.UiStyle
import io.github.leistdev.gogdz.domain.repository.SettingsRepository
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsDataStore(context: Context) : SettingsRepository {
    private val appContext = context.applicationContext

    /**
     * Фиксируем до первого обращения к DataStore: у существующей установки файл настроек уже есть.
     * Нужно, чтобы обновление не включало тёмную тему тем, у кого не было сохранённого выбора темы.
     */
    private val hadSettingsFile = File(appContext.filesDir, "datastore/settings.preferences_pb").exists()

    private val store = appContext.settingsDataStore

    override val settings: Flow<AppSettings> = flow {
        ensureThemeInitialized()
        emitAll(
            store.data
                .map { prefs ->
                    AppSettings(
                        themeMode = prefs[KEY_THEME]
                            ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                            ?: ThemeMode.SYSTEM,
                        uiStyle = prefs[KEY_UI_STYLE]
                            ?.let { name -> UiStyle.entries.firstOrNull { it.name == name } }
                            ?: UiStyle.OPENCODE_V2,
                        autoDownloadFavoriteTextbooks = prefs[KEY_AUTO_DOWNLOAD] ?: true,
                        allowMobileDownloads = prefs[KEY_ALLOW_MOBILE] ?: false,
                    )
                }
                .distinctUntilChanged(),
        )
    }

    private suspend fun ensureThemeInitialized() {
        val defaultTheme = if (hadSettingsFile) ThemeMode.SYSTEM else ThemeMode.DARK
        store.edit { prefs ->
            if (KEY_THEME !in prefs) {
                prefs[KEY_THEME] = defaultTheme.name
            }
        }
    }

    override suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[KEY_THEME] = mode.name }
    }

    override suspend fun setUiStyle(style: UiStyle) {
        store.edit { it[KEY_UI_STYLE] = style.name }
    }

    override suspend fun setAutoDownloadFavoriteTextbooks(enabled: Boolean) {
        store.edit { it[KEY_AUTO_DOWNLOAD] = enabled }
    }

    override suspend fun setAllowMobileDownloads(enabled: Boolean) {
        store.edit { it[KEY_ALLOW_MOBILE] = enabled }
    }

    override suspend fun currentSettings(): AppSettings = settings.first()

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme_mode")
        val KEY_UI_STYLE = stringPreferencesKey("ui_style")
        val KEY_AUTO_DOWNLOAD = booleanPreferencesKey("auto_download_favorite_textbooks")
        val KEY_ALLOW_MOBILE = booleanPreferencesKey("allow_mobile_downloads")
    }
}
