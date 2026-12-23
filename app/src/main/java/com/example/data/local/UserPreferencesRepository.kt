package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fajr_prefs")

enum class ThemeMode(val titleAr: String) {
    SYSTEM("تلقائي"),
    LIGHT("فاتح"),
    DARK("داكن")
}

data class UserPrefsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val wordLanguage: String = "AR",
    val autoUpdatesEnabled: Boolean = true,
    val betaUpdatesEnabled: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        /** Written by versions before 1.1, which only knew dark and light. */
        val LEGACY_DARK_THEME = booleanPreferencesKey("dark_theme")
        val WORD_LANGUAGE = stringPreferencesKey("word_language")
        val AUTO_UPDATES_ENABLED = booleanPreferencesKey("auto_updates_enabled")
        val BETA_UPDATES_ENABLED = booleanPreferencesKey("beta_updates_enabled")
    }

    val userPrefs: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        UserPrefsState(
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: when (prefs[Keys.LEGACY_DARK_THEME]) {
                    true -> ThemeMode.DARK
                    false -> ThemeMode.LIGHT
                    null -> ThemeMode.SYSTEM
                },
            wordLanguage = prefs[Keys.WORD_LANGUAGE] ?: "AR",
            autoUpdatesEnabled = prefs[Keys.AUTO_UPDATES_ENABLED] ?: true,
            betaUpdatesEnabled = prefs[Keys.BETA_UPDATES_ENABLED] ?: false
        )
    }

    suspend fun setAutoUpdatesEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_UPDATES_ENABLED] = enabled
            if (!enabled) prefs[Keys.BETA_UPDATES_ENABLED] = false
        }
    }

    suspend fun setBetaUpdatesEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BETA_UPDATES_ENABLED] = enabled
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs -> prefs[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setWordLanguage(lang: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WORD_LANGUAGE] = lang
        }
    }
}
