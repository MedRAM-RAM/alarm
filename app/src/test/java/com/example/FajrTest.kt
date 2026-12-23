package com.example

import com.example.alarm.AlarmScheduler
import com.example.alarm.Fajr
import com.example.data.local.AlarmEntity
import com.example.data.local.City
import com.example.data.local.PrayerMethod
import com.example.data.local.PrayerPlace
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs

class FajrTest {
    private val home = TimeZone.getDefault()

    @After fun backHome() = TimeZone.setDefault(home)

    private fun city(name: String) = City.all.first { it.name == name }.place

    /** Fajr in UTC as api.aladhan.com gave it, with the city's own method and the angle-based rule for high latitudes. */
    @Test fun agreesWithPublishedTimes() {
        val published = """
            مكة المكرمة 2027-01-15 02:41
            الرياض 2027-06-21 00:33
            القاهرة 2027-03-20 02:33
            دبي 2027-10-05 00:56
            الدار البيضاء 2027-12-01 05:43
            الجزائر 2027-08-10 03:23
            إسطنبول 2027-05-01 01:17
            كوالالمبور 2027-02-11 22:08
            جاكرتا 2027-09-23 21:25
            نيويورك 2027-07-04 07:52
            لندن 2027-06-21 01:31
            أوسلو 2027-06-21 00:21
            أوسلو 2027-12-21 05:32
            سيدني 2027-12-21 16:56
            أوكلاند 2027-06-21 18:01
            فانكوفر 2027-04-02 12:16
        """.trimIndent().lines()
        published.forEach { line ->
            val (name, date, time) = Regex("(.+) (\\S+) (\\S+)").matchEntire(line)!!.destructured
            val (year, month, day) = date.split('-').map { it.toInt() }
            val (hour, minute) = time.split(':').map { it.toInt() }
            val worked = (Fajr.millis(year, month - 1, day, city(name)) / 60_000).mod(1440)
            assertTrue("$line, worked out ${worked / 60}:${worked % 60}", abs(worked - (hour * 60 + minute)) <= 1)
        }
    }

    @Test fun everyPlaceHasAFajrEveryDay() {
        for (latitude in -90..90 step 5) for (method in PrayerMethod.entries) for (day in 1..366 step 5) {
            val at = Fajr.millis(2028, 0, day, PrayerPlace("", latitude.toDouble(), 0.0, method))
            val midnight = Fajr.millis(2028, 0, day, PrayerPlace("", 0.0, 0.0, method)) / 86_400_000 * 86_400_000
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

    @Test fun placesAreNamedAndFound() {
        assertEquals("جدة" to PrayerMethod.UMM_AL_QURA, PrayerPlace.at(21.55, 39.2).run { name to method })
        assertEquals("قرب القاهرة" to PrayerMethod.EGYPT, PrayerPlace.at(30.2, 31.6).run { name to method })
        assertEquals("موقعي", PrayerPlace.at(21.0, 50.0).name)
        assertEquals("الإسكندرية", City.search("اسكندريه").first().name)
        assertEquals("مكة المكرمة", City.search("مكه").first().name)
        assertEquals(City.all.size, City.all.distinctBy { it.name }.size)
    }
}
