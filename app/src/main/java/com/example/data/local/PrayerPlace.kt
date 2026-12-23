package com.example.data.local

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How far below the horizon the sun stands at Fajr, and the [minutes] an authority puts on top to be safe, its way of
 * rounding included. Checked against the timetables of JAKIM (Malaysia), Kemenag (Indonesia), MUIS (Singapore), the
 * Muftiyat of Kazakhstan and Diyanet (Turkey, which the first one fits).
 */
enum class PrayerMethod(val titleAr: String, val angle: Double, val minutes: Double, vararg val countries: String) {
    WORLD_LEAGUE("رابطة العالم الإسلامي", 18.0, 0.0),
    UMM_AL_QURA("أم القرى", 18.5, 0.0, "SA"),
    EGYPT("الهيئة المصرية للمساحة", 19.5, 0.0, "EG"),
    DUBAI("دبي", 18.2, 0.0, "AE"),
    MOROCCO("المغرب", 19.0, 0.0, "MA", "EH"),
    SOUTHEAST_ASIA("سنغافورة", 20.0, .5, "SG", "BN"),
    MALAYSIA("ماليزيا", 18.0, 1.5, "MY"),
    INDONESIA("إندونيسيا", 20.0, 2.5, "ID"),
    KAZAKHSTAN("كازاخستان", 15.0, 0.0, "KZ"),
    IRAN("جامعة طهران", 17.7, 0.0, "IR"),
    RUSSIA("مسلمو روسيا", 16.0, 0.0, "RU"),
    NORTH_AMERICA("أمريكا الشمالية", 15.0, 0.0, "US", "CA"),
    FRANCE("مسلمو فرنسا", 12.0, 0.0);

    companion object {
        fun of(country: String) = entries.firstOrNull { country in it.countries } ?: WORLD_LEAGUE
    }
}

/** How far a time may be moved by hand to agree with the mosque nearby, in minutes. */
val FAJR_CORRECTIONS = -30..30

/** Where Fajr is worked out for, by which rule, and by how many minutes it is put right by hand. */
data class PrayerPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    /** Null for a place that was saved before 1.3. */
    val country: String?,
    val method: PrayerMethod = PrayerMethod.of(country.orEmpty()),
    val correction: Int = 0
) {
    /** A method that was picked by hand goes along to the new place; the minutes belong to the old one. */
    fun keepingMethodOf(old: PrayerPlace?): PrayerPlace =
        if (old?.country == null || old.method == PrayerMethod.of(old.country)) this else copy(method = old.method)
}

/**
 * Kept in device-protected storage, like the alarms: after a reboot the next Fajr is worked out before the phone is
 * first unlocked, when the other settings cannot be read yet.
 */
class PrayerPlaceStore(context: Context) {
    private val prefs = context.createDeviceProtectedStorageContext().getSharedPreferences("prayer_place", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(read())
    val place: StateFlow<PrayerPlace?> = current.asStateFlow()

    fun save(place: PrayerPlace) {
        prefs.edit {
            putString("name", place.name)
            putString("latitude", place.latitude.toString())
            putString("longitude", place.longitude.toString())
            putString("country", place.country)
            putString("method", place.method.name)
            putInt("correction", place.correction)
        }
        current.value = place
    }

    private fun read(): PrayerPlace? {
        return PrayerPlace(
            prefs.getString("name", null) ?: return null,
            prefs.getString("latitude", null)?.toDoubleOrNull() ?: return null,
            prefs.getString("longitude", null)?.toDoubleOrNull() ?: return null,
            prefs.getString("country", null),
            PrayerMethod.entries.firstOrNull { it.name == prefs.getString("method", null) } ?: PrayerMethod.WORLD_LEAGUE,
            prefs.getInt("correction", 0).coerceIn(FAJR_CORRECTIONS)
        )
    }
}
