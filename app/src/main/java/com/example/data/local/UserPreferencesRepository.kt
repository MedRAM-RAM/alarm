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

/**
 * The colours of the app, each in light and in dark. All but the first three have lights drifting behind the pages,
 * and those of the last one never stop changing colour.
 */
enum class Look(val titleAr: String) {
    MONO("أحادي"),
    PURE("خالص"),
    SAND("رملي"),
    DAWN("فجر"),
    SUNSET("غروب"),
    ROSE("ورد"),
    SEA("بحر"),
    AURORA("شفق"),
    OASIS("واحة"),
    SPECTRUM("طيف")
}

enum class ClockFace(val titleAr: String) {
    TICKS("شرطات"),
    DOTS("نقاط"),
    ARC("قوس"),
    RAYS("أشعة"),
    SQUARE("مربع"),
    HANDS("عقارب")
}

/** How much of the wallpaper shows through a widget. */
enum class WidgetGround(val titleAr: String, val alpha: Float) {
    SOLID("معتمة", 1f),
    GLASS("نصف شفافة", .6f),
    CLEAR("شفافة", 0f)
}

data class UserPrefsState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val look: Look = Look.MONO,
    val clockFace: ClockFace = ClockFace.TICKS,
    /** Null is the look of the app. */
    val widgetLook: Look? = null,
    val widgetTheme: ThemeMode = ThemeMode.DARK,
    val widgetGround: WidgetGround = WidgetGround.SOLID,
    val animationsEnabled: Boolean = true,
    val watchAlertsEnabled: Boolean = false,
    val wordLanguage: String = "AR",
    val autoUpdatesEnabled: Boolean = true,
    val betaUpdatesEnabled: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        /** Written by versions before 1.1, which only knew dark and light. */
        val LEGACY_DARK_THEME = booleanPreferencesKey("dark_theme")
        val LOOK = stringPreferencesKey("look")
        val CLOCK_FACE = stringPreferencesKey("clock_face")
        val WIDGET_LOOK = stringPreferencesKey("widget_look")
        val WIDGET_THEME = stringPreferencesKey("widget_theme")
        val WIDGET_GROUND = stringPreferencesKey("widget_ground")
        val ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")
        val WATCH_ALERTS_ENABLED = booleanPreferencesKey("watch_alerts_enabled")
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
            look = Look.entries.firstOrNull { it.name == prefs[Keys.LOOK] } ?: Look.MONO,
            clockFace = ClockFace.entries.firstOrNull { it.name == prefs[Keys.CLOCK_FACE] } ?: ClockFace.TICKS,
            widgetLook = Look.entries.firstOrNull { it.name == prefs[Keys.WIDGET_LOOK] },
            widgetTheme = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.WIDGET_THEME] } ?: ThemeMode.DARK,
            widgetGround = WidgetGround.entries.firstOrNull { it.name == prefs[Keys.WIDGET_GROUND] } ?: WidgetGround.SOLID,
            animationsEnabled = prefs[Keys.ANIMATIONS_ENABLED] ?: true,
            watchAlertsEnabled = prefs[Keys.WATCH_ALERTS_ENABLED] ?: false,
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

    suspend fun setLook(look: Look) {
        context.dataStore.edit { prefs -> prefs[Keys.LOOK] = look.name }
    }

    suspend fun setClockFace(face: ClockFace) {
        context.dataStore.edit { prefs -> prefs[Keys.CLOCK_FACE] = face.name }
    }

    /** Null for the look of the app. */
    suspend fun setWidgetLook(look: Look?) {
        context.dataStore.edit { prefs -> if (look == null) prefs.remove(Keys.WIDGET_LOOK) else prefs[Keys.WIDGET_LOOK] = look.name }
    }

    suspend fun setWidgetTheme(mode: ThemeMode) {
        context.dataStore.edit { prefs -> prefs[Keys.WIDGET_THEME] = mode.name }
    }

    suspend fun setWidgetGround(ground: WidgetGround) {
        context.dataStore.edit { prefs -> prefs[Keys.WIDGET_GROUND] = ground.name }
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.ANIMATIONS_ENABLED] = enabled }
    }

    suspend fun setWatchAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.WATCH_ALERTS_ENABLED] = enabled }
    }

    suspend fun setWordLanguage(lang: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WORD_LANGUAGE] = lang
        }
    }
}
