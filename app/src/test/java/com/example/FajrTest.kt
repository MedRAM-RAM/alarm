package com.example

import com.example.alarm.AlarmScheduler
import com.example.alarm.Fajr
import com.example.data.local.AlarmEntity
import com.example.data.local.Cities
import com.example.data.local.City
import com.example.data.local.PrayerMethod
import com.example.data.local.PrayerPlace
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

class FajrTest {
    private val home = TimeZone.getDefault()

    @After fun backHome() = TimeZone.setDefault(home)

    private fun city(name: String) = cities.all.first { it.name == name }.place

    /**
     * Fajr in UTC. The first rows are what api.aladhan.com gave, with the city's own method and the angle-based rule for
     * high latitudes; the others are official: JAKIM, Kemenag, MUIS, the Muftiyat of Kazakhstan and Diyanet.
     */
    @Test fun agreesWithPublishedTimes() {
        val published = """
            مكة المكرمة 2027-01-15 02:41
            الرياض 2027-06-21 00:33
            القاهرة 2027-03-20 02:33
            دبي 2027-10-05 00:56
            الدار البيضاء 2027-12-01 05:43
            الجزائر 2027-08-10 03:23
            إسطنبول 2027-05-01 01:17
            نيويورك 2027-07-04 07:52
            لندن 2027-06-21 01:31
            أوسلو 2027-06-21 00:21
            أوسلو 2027-12-21 05:32
            سيدني 2027-12-21 16:56
            أوكلاند 2027-06-21 18:01
            فانكوفر 2027-04-02 12:16
            كوالالمبور 2026-02-15 22:19
            كوالالمبور 2026-05-17 21:50
            كوالالمبور 2026-08-16 22:01
            كوالالمبور 2026-11-15 21:49
            جاكرتا 2027-03-04 21:43
            جاكرتا 2027-03-11 21:43
            سنغافورة 2025-02-15 21:58
            سنغافورة 2025-05-17 21:35
            سنغافورة 2025-08-16 21:46
            سنغافورة 2025-11-15 21:27
            ألماتي 2026-02-15 00:31
            ألماتي 2026-05-17 21:49
            ألماتي 2026-08-16 22:30
            ألماتي 2026-11-15 00:23
            إسطنبول 2026-12-22 03:47
            إسطنبول 2026-12-30 03:50
        """.trimIndent().lines()
        published.forEach { line ->
            val (name, date, time) = Regex("(.+) (\\S+) (\\S+)").matchEntire(line)!!.destructured
            val (year, month, day) = date.split('-').map { it.toInt() }
            val (hour, minute) = time.split(':').map { it.toInt() }
            val worked = (Fajr.millis(year, month - 1, day, city(name)) / 60_000).mod(1440)
            // JAKIM has one time for a whole zone, which is a little further west.
            val near = if (name == "كوالالمبور") 2 else 1
            assertTrue("$line, worked out ${worked / 60}:${worked % 60}", abs(worked - (hour * 60 + minute)) <= near)
        }
    }

    @Test fun everyPlaceHasAFajrEveryDay() {
        for (latitude in -90..90 step 5) for (method in PrayerMethod.entries) for (day in 1..366 step 5) {
            val at = Fajr.millis(2028, 0, day, PrayerPlace("", latitude.toDouble(), 0.0, null, method))
            val midnight = Fajr.millis(2028, 0, day, PrayerPlace("", 0.0, 0.0, null, method)) / 86_400_000 * 86_400_000
            assertTrue("$latitude $method $day", at in midnight - 3_600_000..midnight + 12 * 3_600_000)
        }
    }

    @Test fun alarmFollowsThePrayer() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
        fun at(day: Int, hour: Int, minute: Int) = Calendar.getInstance().apply { clear(); set(2027, 5, day, hour, minute) }.timeInMillis
        val riyadh = city("الرياض")
        val daily = AlarmEntity(hour = 0, minute = 0, repeatDaysBitmask = 127, fajrOffset = 0)
        // 21 June 2027 is a Monday, and Fajr is at 3:33.
        assertEquals(at(21, 3, 33), AlarmScheduler.computeNextTriggerMillis(daily, at(20, 22, 0), riyadh))
        assertEquals(at(21, 3, 13), AlarmScheduler.computeNextTriggerMillis(daily.copy(fajrOffset = -20), at(21, 0, 5), riyadh))
        assertEquals(at(22, 3, 33), AlarmScheduler.computeNextTriggerMillis(daily, at(21, 3, 33), riyadh))
        val friday = daily.copy(repeatDaysBitmask = com.example.data.local.RepeatDays.toggleDay(0, Calendar.FRIDAY))
        assertEquals(at(25, 3, 34), AlarmScheduler.computeNextTriggerMillis(friday, at(21, 12, 0), riyadh))
        // The phone is at home while the place is on the other side of the world.
        val away = AlarmScheduler.computeNextTriggerMillis(daily, at(21, 12, 0), city("لوس أنجلوس"))
        assertTrue(away in at(21, 12, 0)..at(22, 12, 0))
    }

    @Test fun aPlaceIsPutRightByHand() {
        val riyadh = city("الرياض")
        assertEquals(Fajr.millis(2027, 5, 21, riyadh) - 4 * 60_000, Fajr.millis(2027, 5, 21, riyadh.copy(correction = -4)))
        // The minutes belong to the place, a method picked by hand to the user.
        val moved = city("القاهرة").keepingMethodOf(riyadh.copy(method = PrayerMethod.FRANCE, correction = -4))
        assertEquals(PrayerMethod.FRANCE to 0, moved.method to moved.correction)
        assertEquals(PrayerMethod.EGYPT, city("القاهرة").keepingMethodOf(riyadh).method)
        assertEquals(PrayerMethod.EGYPT, city("القاهرة").keepingMethodOf(riyadh.copy(country = null)).method)
    }

    @Test fun placesAreNamedAndFound() {
        assertEquals("جدة" to PrayerMethod.UMM_AL_QURA, cities.placeAt(21.55, 39.2).run { name to method })
        assertEquals(PrayerMethod.EGYPT, cities.placeAt(30.2, 31.6).method)
        assertEquals("موقعي", cities.placeAt(21.0, 50.0).name)
        // Just across the date line from the towns of Fiji.
        assertEquals("FJ", cities.placeAt(-16.8, -179.99).country)
        fun found(typed: String, here: String = "") = cities.search(typed, here).first().name
        assertEquals("الإسكندرية", found("اسكندريه"))
        assertEquals("مكة المكرمة", found("مكه", "SA"))
        assertEquals("ساو باولو", found("são p"))
        assertEquals("ساو باولو", found("sao paulo"))
        assertEquals("الدار البيضاء", found("المغرب"))
        assertEquals("الدار البيضاء", found("", "MA"))
        assertEquals("طرابلس الشام", found("طرابلس", "LB"))
        assertEquals(emptyList<City>(), cities.search("ظظظ", ""))
    }

    @Test fun everyCountryHasItsCities() {
        assertTrue(cities.all.size > 60_000)
        // The uninhabited ones, and two codes for what is listed under others.
        val without = setOf("AQ", "BV", "HM", "TF", "UM", "IO", "AC", "CP", "DG", "EA", "IC", "TA", "CQ", "SX", "TK", "PN", "GS")
        assertEquals(emptySet<String>(), Locale.getISOCountries().toSet() - cities.all.map { it.country }.toSet() - without)
        assertTrue(cities.all.all { it.name.isNotBlank() && it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 })
    }

    private companion object {
        val cities by lazy { File("src/main/assets/cities.txt").bufferedReader().useLines(Cities::parse) }
    }
}
