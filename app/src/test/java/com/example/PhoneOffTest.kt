package com.example

import android.app.Activity
import android.content.pm.PermissionInfo
import android.provider.AlarmClock
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmScheduler
import com.example.alarm.PhoneStarter
import com.example.alarm.copyToPhoneClock
import com.example.data.local.AlarmEntity
import com.example.data.local.RepeatDays
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhoneOffTest {
    private val app = ApplicationProvider.getApplicationContext<FajrAlarmApplication>()

    private fun service(protection: Int) = shadowOf(app.packageManager).addPermissionInfo(
        PermissionInfo().apply { name = PhoneStarter.PERMISSION; packageName = "com.qualcomm.qti.poweroffalarm"; protectionLevel = protection }
    )

    /** What the service was told so far. */
    private fun told() = shadowOf(app).broadcastIntents
        .filter { it.`package` == "com.qualcomm.qti.poweroffalarm" }
        .map { it.action!!.substringAfterLast('.') to it.getLongExtra("time", 0L) }

    private fun assertTold(expected: List<Pair<String, Long>>) {
        repeat(250) { if (told().size < expected.size) Thread.sleep(20) }
        assertEquals(expected, told())
    }

    @Test
    fun offeredOnlyWhereTheServiceIsOpenToOtherApps() {
        assertFalse(PhoneStarter(app).isAvailable)
        service(PermissionInfo.PROTECTION_SIGNATURE)
        assertFalse(PhoneStarter(app).isAvailable)
        service(PermissionInfo.PROTECTION_DANGEROUS)
        assertTrue(PhoneStarter(app).isAvailable)
    }

    @Test
    fun phoneStartsForTheNextRing() = runBlocking {
        service(PermissionInfo.PROTECTION_DANGEROUS)
        val container = app.container
        suspend fun next() = AlarmScheduler.nextRing(container.alarmRepository.getAllAlarmsOnce())!!.second
        val later = Calendar.getInstance().apply { add(Calendar.HOUR_OF_DAY, 5) }
        container.followNextRing()
        container.alarmRepository.saveAlarm(
            AlarmEntity(hour = later.get(Calendar.HOUR_OF_DAY), minute = later.get(Calendar.MINUTE), repeatDaysBitmask = RepeatDays.EVERY_DAY)
        )
        val daily = next()
        assertTold(emptyList())

        container.phoneStarter.turn(true)
        assertTold(listOf("SET_ALARM" to daily))

        container.alarmRepository.startNap(10)
        val nap = next()
        assertTrue(nap < daily)
        assertTold(listOf("SET_ALARM" to daily, "CANCEL_ALARM" to daily, "SET_ALARM" to nap))

        container.phoneStarter.turn(false)
        assertTold(listOf("SET_ALARM" to daily, "CANCEL_ALARM" to daily, "SET_ALARM" to nap, "CANCEL_ALARM" to nap))
    }

    @Test
    fun copyForThePhonesOwnClock() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        assertTrue(copyToPhoneClock(activity, AlarmEntity(hour = 6, minute = 45, label = "العمل", repeatDaysBitmask = RepeatDays.WORK_DAYS)))
        shadowOf(activity).nextStartedActivity.run {
            assertEquals(AlarmClock.ACTION_SET_ALARM, action)
            assertEquals(6 to 45, getIntExtra(AlarmClock.EXTRA_HOUR, -1) to getIntExtra(AlarmClock.EXTRA_MINUTES, -1))
            assertEquals("العمل", getStringExtra(AlarmClock.EXTRA_MESSAGE))
            assertEquals((Calendar.SUNDAY..Calendar.THURSDAY).toList(), getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS))
        }
        // Tomorrow Fajr is at another minute, so its copy must not repeat.
        copyToPhoneClock(activity, AlarmEntity(hour = 5, minute = 11, repeatDaysBitmask = RepeatDays.EVERY_DAY, fajrOffset = 0))
        assertNull(shadowOf(activity).nextStartedActivity.getIntegerArrayListExtra(AlarmClock.EXTRA_DAYS))
    }
}
