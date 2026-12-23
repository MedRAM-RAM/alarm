package com.example

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmReceiver
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmRepository
import com.example.data.local.AppDatabase
import com.example.data.local.PrayerPlace
import com.example.data.local.PrayerPlaceStore
import com.example.data.local.RepeatDays
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AlarmRepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var database: AppDatabase
    private lateinit var alarms: AlarmRepository

    @Before fun open() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        alarms = AlarmRepository(database.alarmDao(), AlarmScheduler(context), PrayerPlaceStore(context))
    }

    @After fun close() = database.close()

    /** What AlarmManager holds: the action of each pending ring and its time. */
    private fun pending() = shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms
        .associate { shadowOf(it.operation).savedIntent.action to it.triggerAtMs }

    private suspend fun stored(id: Long) = alarms.getAllAlarmsOnce().first { it.id == id }

    private fun inMinutes(minutes: Int): AlarmEntity {
        val time = Calendar.getInstance().apply { add(Calendar.MINUTE, minutes) }
        return AlarmEntity(hour = time.get(Calendar.HOUR_OF_DAY), minute = time.get(Calendar.MINUTE))
    }

    /** The editor asks before leaving only when the draft differs from what it was opened with. */
    @Test fun untouchedDraftsAreEqualAndStampedWhenStored() = runBlocking {
        assertEquals(0L, AlarmEntity(hour = 6, minute = 30).createdAt)
        val id = alarms.saveAlarm(AlarmEntity(hour = 6, minute = 30))
        val created = stored(id).createdAt
        assertTrue(created > 0L)
        alarms.saveAlarm(stored(id).copy(minute = 45))
        assertEquals(created, stored(id).createdAt)
    }

    @Test fun oneShotIsSpentAsItRings() = runBlocking {
        val id = alarms.saveAlarm(inMinutes(60))
        assertEquals(stored(id).nextTriggerMillis, pending()[AlarmReceiver.ACTION_TRIGGER_ALARM])

        alarms.onRinging(id, isSnooze = false)
        assertFalse(stored(id).isEnabled)
        assertTrue(pending().isEmpty())
    }

    @Test fun snoozeRingsBesideTheNextDayAndEndsWithTheChallenge() = runBlocking {
        val id = alarms.saveAlarm(inMinutes(60).copy(repeatDaysBitmask = RepeatDays.EVERY_DAY))
        alarms.onRinging(id, isSnooze = false)
        alarms.snooze(id)
        assertEquals(setOf(AlarmReceiver.ACTION_TRIGGER_ALARM, AlarmReceiver.ACTION_TRIGGER_SNOOZE), pending().keys)

        val again = alarms.onRinging(id, isSnooze = true)!!
        assertEquals(1, again.snoozeCount)
        alarms.finish(again, challengeSeconds = 12)
        assertEquals(setOf(AlarmReceiver.ACTION_TRIGGER_ALARM), pending().keys)
        assertEquals(0, stored(id).snoozeCount)
        assertEquals(listOf(12), alarms.wakeHistory.first().map { it.challengeDurationSeconds })
    }

    @Test fun napLeavesNothingBehind() = runBlocking {
        alarms.startNap(25)
        val nap = alarms.getAllAlarmsOnce().single()
        alarms.finish(alarms.onRinging(nap.id, isSnooze = false)!!, challengeSeconds = 5)
        assertTrue(alarms.getAllAlarmsOnce().isEmpty())
        assertTrue(pending().isEmpty())
    }

    @Test fun skippingMovesTheRingToTheFollowingDay() = runBlocking {
        val id = alarms.saveAlarm(inMinutes(60).copy(repeatDaysBitmask = RepeatDays.EVERY_DAY))
        val first = stored(id).nextTriggerMillis
        alarms.skipNextOccurrence(id)
        assertEquals(first + 24 * HOUR, stored(id).nextTriggerMillis)
        alarms.clearSkipNext(id)
        assertEquals(first, pending()[AlarmReceiver.ACTION_TRIGGER_ALARM])
    }

    @Test fun fajrAlarmMovesWithThePlaceAndTheDay() = runBlocking {
        val riyadh = PrayerPlace("الرياض", 24.69, 46.72, "SA", correction = 2)
        val id = alarms.saveAlarm(AlarmEntity(hour = 5, minute = 0, repeatDaysBitmask = RepeatDays.EVERY_DAY, fajrOffset = -10))
        alarms.setPrayerPlace(riyadh)
        val now = System.currentTimeMillis()
        val alarm = stored(id)
        assertEquals(AlarmScheduler.computeNextTriggerMillis(alarm, now, riyadh), alarm.nextTriggerMillis)
        assertEquals(alarm.nextTriggerMillis, pending()[AlarmReceiver.ACTION_TRIGGER_ALARM])
        // The hour and minute shown everywhere are those of the next ring.
        assertEquals(alarm.nextTriggerMillis, AlarmScheduler.computeNextTriggerMillis(alarm, now))
        // Read again as after a restart.
        assertEquals(riyadh, PrayerPlaceStore(context).place.value)

        alarms.skipNextOccurrence(id)
        val dayAfter = AlarmScheduler.computeNextTriggerMillis(alarm, alarm.nextTriggerMillis, riyadh)
        assertEquals(dayAfter, stored(id).nextTriggerMillis)
        alarms.clearSkipNext(id)
        assertEquals(alarm.nextTriggerMillis, stored(id).nextTriggerMillis)

        alarms.setPrayerPlace(PrayerPlace("الرباط", 34.01, -6.83, "MA"))
        assertTrue(stored(id).nextTriggerMillis != alarm.nextTriggerMillis)
    }

    @Test fun afterRebootALateRingStillGoesOffAndAMissedOneIsReported() = runBlocking {
        val once = alarms.saveAlarm(inMinutes(60))
        val ring = stored(once).nextTriggerMillis
        assertTrue(alarms.rescheduleAll(ring + 5 * MINUTE).isEmpty())
        assertEquals(ring, pending()[AlarmReceiver.ACTION_TRIGGER_ALARM])

        assertEquals(listOf(once), alarms.rescheduleAll(ring + HOUR).map { it.id })
        assertFalse(stored(once).isEnabled)
        assertTrue(alarms.rescheduleAll(ring + HOUR).isEmpty())
    }

    /** The table as version 1.0.x wrote it, in the storage it used. */
    @Test fun alarmsOfTheOldVersionAreKept() = runBlocking {
        val path = context.getDatabasePath(AppDatabase.NAME)
        path.parentFile!!.mkdirs()
        android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(path, null).use {
            it.execSQL(
                "CREATE TABLE alarms (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, hour INTEGER NOT NULL, minute INTEGER NOT NULL, " +
                    "label TEXT NOT NULL, isEnabled INTEGER NOT NULL, repeatDaysBitmask INTEGER NOT NULL, dismissMethod TEXT NOT NULL, " +
                    "wordDifficulty TEXT NOT NULL, patternMode TEXT NOT NULL, customPattern TEXT NOT NULL, snoozeMinutes INTEGER NOT NULL, " +
                    "maxSnoozes INTEGER NOT NULL, skippedUntilMillis INTEGER NOT NULL, vibrate INTEGER NOT NULL, " +
                    "gradualVolume INTEGER NOT NULL, soundPreset TEXT NOT NULL, createdAt INTEGER NOT NULL)"
            )
            it.execSQL(
                "CREATE TABLE wake_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, alarmLabel TEXT NOT NULL, dismissMethod TEXT NOT NULL, " +
                    "dismissedAtMillis INTEGER NOT NULL, snoozeCount INTEGER NOT NULL, challengeDurationSeconds INTEGER NOT NULL)"
            )
            it.execSQL("INSERT INTO alarms VALUES (7, 4, 45, 'الفجر', 1, 127, 'MATH', 'EASY', 'RANDOM_TRACE', '0,1,2,4,6', 5, 2, 0, 1, 1, 'GENTLE_DAWN', 1)")
            it.version = 2
        }
        val old = AppDatabase.open(context)
        val moved = AlarmRepository(old.alarmDao(), AlarmScheduler(context), PrayerPlaceStore(context))
        assertTrue(moved.rescheduleAll().isEmpty())
        val alarm = moved.getAllAlarmsOnce().single()
        assertEquals(listOf(7L, 4, 45, "الفجر", "MATH", 5, 2), alarm.run { listOf(id, hour, minute, label, dismissMethod, snoozeMinutes, maxSnoozes) })
        assertEquals(alarm.nextTriggerMillis, pending()[AlarmReceiver.ACTION_TRIGGER_ALARM])
        assertFalse(path.exists())
        old.close()
    }

    private companion object {
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
    }
}
