package com.example.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

class City(
    /** In Arabic where it has such a name, else as it is written there. */
    val name: String,
    latin: String,
    val country: String,
    /** Tells apart the cities of one country that share a name. */
    val region: String?,
    val latitude: Double,
    val longitude: Double
) {
    val place get() = PrayerPlace(name, latitude, longitude, country)
    internal val key = plain(name)
    internal val latinKey = if (latin == name) key else plain(latin)
}

/**
 * The towns of the world above 5000 people, and smaller ones of the Arab countries too, the largest first. Written by
 * tools/make_cities.py. They take some memory, so whoever shows them loads them and lets go of them again.
 */
class Cities(val all: List<City>) {
    private val countries = all.mapTo(HashSet()) { it.country }.associateWith {
        Locale.Builder().setRegion(it).build().getDisplayCountry(Locale.forLanguageTag("ar"))
    }

    fun countryOf(city: City): String = countries.getValue(city.country)

    /**
     * Finds cities by their name in Arabic or Latin letters, however it is typed (أ or ا, ة or ه, with or without ال),
     * or by their country. Among equals those in the country [here] come first, and then the larger ones.
     */
    fun search(query: String, here: String): List<City> {
        val typed = plain(query)
        if (typed.isEmpty()) return all.filter { it.country == here }.ifEmpty { all }
        val inCountry = countries.mapValues { (_, name) ->
            val key = plain(name)
            if (key == typed) 1 else if (key.startsWith(typed)) 4 else NOT_FOUND
        }
        // A whole word counts like the whole name: مكه is مكة المكرمة before a small town called مكة.
        fun named(key: String) = key.startsWith(typed) && (key.length == typed.length || key[typed.length] == ' ')
        fun rank(city: City): Int = minOf(
            inCountry.getValue(city.country),
            when {
                named(city.key) || named(city.latinKey) -> 0
                city.key.startsWith(typed) || city.latinKey.startsWith(typed) -> 2
                typed in city.key || typed in city.latinKey -> 3
                else -> NOT_FOUND
            }
        )
        return all.map { it to rank(it) }.filter { it.second != NOT_FOUND }
            .sortedBy { (city, rank) -> rank * 2 + if (city.country == here) 0 else 1 }.map { it.first }
    }

    /** A measured position, named after the city it is in or near. */
    fun placeAt(latitude: Double, longitude: Double): PrayerPlace {
        fun away(city: City) = 111 * hypot(
            city.latitude - latitude,
            // Across the date line too.
            ((city.longitude - longitude + 540).mod(360.0) - 180) * cos(latitude * PI / 180)
        )
        val near = all.minBy(::away)
        val name = when (away(near).toInt()) {
            in 0..10 -> near.name
            in 11..80 -> "قرب ${near.name}"
            else -> "موقعي"
        }
        return PrayerPlace(name, latitude, longitude, near.country)
    }

    companion object {
        private const val NOT_FOUND = 9

        suspend fun load(context: Context): Cities = withContext(Dispatchers.IO) {
            context.assets.open("cities.txt").bufferedReader().useLines(::parse)
        }

        /** "=MA", then its cities: Arabic name or nothing, Latin name, hundredths of a degree north and east, region. */
        fun parse(lines: Sequence<String>): Cities {
            var country = ""
            val all = ArrayList<City>(70_000)
            lines.forEach { line ->
                if (line.startsWith('=')) {
                    country = line.substring(1)
                } else {
                    val parts = line.split('|')
                    all += City(
                        parts[0].ifEmpty { parts[1] }, parts[1], country, parts.getOrNull(4),
                        parts[2].toInt() / 100.0, parts[3].toInt() / 100.0
                    )
                }
            }
            return Cities(all)
        }
    }
}

/** A name without what people type differently. */
private fun plain(name: String): String {
    val folded = if (name.any { it in 'À'..'ɏ' || it in 'Ḁ'..'ỿ' }) Normalizer.normalize(name, Normalizer.Form.NFD) else name
    return buildString(folded.length) {
        folded.trim().forEach { typed ->
            when (val char = typed.lowercaseChar()) {
                'أ', 'إ', 'آ', 'ٱ' -> append('ا')
                'ة' -> append('ه')
                'ى', 'ئ' -> append('ي')
                'ؤ' -> append('و')
                'گ', 'ڭ' -> append('ك')
                '-' -> append(' ')
                'ø' -> append('o')
                'ł' -> append('l')
                'đ' -> append('d')
                'ı' -> append('i')
                'ə' -> append('a')
                'ß' -> append("ss")
                'æ' -> append("ae")
                'ـ', '\'', '’', '‘', '`', 'ʼ', 'ʻ' -> Unit
                in '\u064B'..'\u0652', in '\u0300'..'\u036F' -> Unit
                else -> append(char)
            }
        }
    }.split(' ').joinToString(" ") { it.removePrefix("ال") }
}
