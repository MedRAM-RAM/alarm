package com.example.alarm

import com.example.data.local.PrayerPlace
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * The time of the dawn prayer, worked out on the phone: the moment before sunrise when the sun stands
 * [com.example.data.local.PrayerMethod.angle] degrees below the horizon. The sun's place comes from the low-precision
 * formulas of the Astronomical Almanac, which are good to a few seconds of time.
 */
object Fajr {
    private const val HOUR = 3_600_000.0
    private const val DAY = 86_400_000L
    /** Noon of 1 January 2000, where the formulas count from. */
    private const val J2000 = 946_728_000_000L
    /** The sun's edge on the horizon, refraction included. */
    private const val SUNRISE = .833

    /** Fajr of a calendar day (month from 0, as in [Calendar]) at [place], to the nearest minute. */
    fun millis(year: Int, month: Int, day: Int, place: PrayerPlace): Long {
        val midnight = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { clear(); set(year, month, day) }.timeInMillis
        // shortcut: beyond 65° the times of latitude 65 are used, where the sun still rises and sets every day.
        val latitude = place.latitude.coerceIn(-65.0, 65.0)

        /** The sun [angle] degrees below the horizon before noon, or null when it never gets that low. */
        fun sunAt(angle: Double): Double? {
            var at = midnight + (6 - place.longitude / 15) * HOUR
            repeat(3) {
                val (declination, equation) = sun(at)
                val turn = (-sin(angle.rad) - sin(latitude.rad) * sin(declination)) / (cos(latitude.rad) * cos(declination))
                if (turn < -1) return null
                at = midnight + (12 - place.longitude / 15 - equation - acos(turn.coerceAtMost(1.0)) * 12 / PI) * HOUR
            }
            return at
        }

        val sunrise = checkNotNull(sunAt(SUNRISE))
        val noon = midnight + (12 - place.longitude / 15 - sun(sunrise).second) * HOUR
        val night = DAY - 2 * (noon - sunrise)
        // Where twilight lasts all night in summer, Fajr takes its share of the night instead: the angle's part of 60.
        val earliest = sunrise - night * place.method.angle / 60
        val fajr = sunAt(place.method.angle)?.coerceAtLeast(earliest) ?: earliest
        return (fajr / 60_000 + place.method.minutes + place.correction).roundToLong() * 60_000
    }

    /** Declination in radians, and how many hours a sundial is ahead of the clock. */
    private fun sun(atMillis: Double): Pair<Double, Double> {
        val days = (atMillis - J2000) / DAY
        val anomaly = (357.529 + .98560028 * days).rad
        val mean = 280.459 + .98564736 * days
        val longitude = (mean + 1.915 * sin(anomaly) + .020 * sin(2 * anomaly)).rad
        val tilt = (23.439 - .00000036 * days).rad
        val ascension = atan2(cos(tilt) * sin(longitude), cos(longitude)) * 12 / PI
        val equation = (mean / 15 - ascension).mod(24.0).let { if (it > 12) it - 24 else it }
        return asin(sin(tilt) * sin(longitude)) to equation
    }

    private val Double.rad get() = this * PI / 180
}
