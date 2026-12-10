package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fajr_prefs")

data class UserPrefsState(
    val cityName: String = "الرياض",
    val latitude: Double = 24.7136,
    val longitude: Double = 46.6753,
    val isDarkTheme: Boolean = true,
    val wordLanguage: String = "AR",
    val cachedTempC: Double? = null,
    val cachedFeelsLikeC: Double? = null,
    val cachedWeatherCode: Int? = null,
    val cachedHighC: Double? = null,
    val cachedLowC: Double? = null,
    val cachedWindKmh: Double? = null,
    val cachedHumidity: Int? = null,
    val cachedUpdatedMillis: Long? = null,
    val autoUpdatesEnabled: Boolean = false,
    val betaUpdatesEnabled: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val CITY_NAME = stringPreferencesKey("city_name")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val WORD_LANGUAGE = stringPreferencesKey("word_language")
        val CACHED_TEMP = doublePreferencesKey("cached_temp")
        val CACHED_FEELS_LIKE = doublePreferencesKey("cached_feels_like")
        val CACHED_WEATHER_CODE = intPreferencesKey("cached_weather_code")
        val CACHED_HIGH = doublePreferencesKey("cached_high")
        val CACHED_LOW = doublePreferencesKey("cached_low")
        val CACHED_WIND = doublePreferencesKey("cached_wind")
        val CACHED_HUMIDITY = intPreferencesKey("cached_humidity")
        val CACHED_UPDATED = longPreferencesKey("cached_updated")
        val AUTO_UPDATES_ENABLED = booleanPreferencesKey("auto_updates_enabled")
        val BETA_UPDATES_ENABLED = booleanPreferencesKey("beta_updates_enabled")
    }

    val userPrefs: Flow<UserPrefsState> = context.dataStore.data.map { prefs ->
        UserPrefsState(
            cityName = prefs[Keys.CITY_NAME] ?: "الرياض",
            latitude = prefs[Keys.LATITUDE] ?: 24.7136,
            longitude = prefs[Keys.LONGITUDE] ?: 46.6753,
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            wordLanguage = prefs[Keys.WORD_LANGUAGE] ?: "AR",
            cachedTempC = prefs[Keys.CACHED_TEMP],
            cachedFeelsLikeC = prefs[Keys.CACHED_FEELS_LIKE],
            cachedWeatherCode = prefs[Keys.CACHED_WEATHER_CODE],
            cachedHighC = prefs[Keys.CACHED_HIGH],
            cachedLowC = prefs[Keys.CACHED_LOW],
            cachedWindKmh = prefs[Keys.CACHED_WIND],
            cachedHumidity = prefs[Keys.CACHED_HUMIDITY],
            cachedUpdatedMillis = prefs[Keys.CACHED_UPDATED],
            autoUpdatesEnabled = prefs[Keys.AUTO_UPDATES_ENABLED] ?: false,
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

    suspend fun updateLocation(cityName: String, latitude: Double, longitude: Double) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CITY_NAME] = cityName
            prefs[Keys.LATITUDE] = latitude
            prefs[Keys.LONGITUDE] = longitude
        }
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = isDark
        }
    }

    suspend fun setWordLanguage(lang: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.WORD_LANGUAGE] = lang
        }
    }

    suspend fun saveCachedWeather(
        tempC: Double,
        feelsLikeC: Double,
        weatherCode: Int,
        highC: Double?,
        lowC: Double?,
        windKmh: Double?,
        humidity: Int?
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CACHED_TEMP] = tempC
            prefs[Keys.CACHED_FEELS_LIKE] = feelsLikeC
            prefs[Keys.CACHED_WEATHER_CODE] = weatherCode
            if (highC == null) prefs.remove(Keys.CACHED_HIGH) else prefs[Keys.CACHED_HIGH] = highC
            if (lowC == null) prefs.remove(Keys.CACHED_LOW) else prefs[Keys.CACHED_LOW] = lowC
            if (windKmh == null) prefs.remove(Keys.CACHED_WIND) else prefs[Keys.CACHED_WIND] = windKmh
            if (humidity == null) prefs.remove(Keys.CACHED_HUMIDITY) else prefs[Keys.CACHED_HUMIDITY] = humidity
            prefs[Keys.CACHED_UPDATED] = System.currentTimeMillis()
        }
    }
}
