package com.example

import com.example.alarm.AlarmChallengeGenerator
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.RepeatDays
import com.example.data.local.WordDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExampleUnitTest {

    @Test
    fun randomWordGeneration_returnsNonEmptyWordForAllDifficulties() {
        for (diff in WordDifficulty.entries) {
            val arWord = AlarmChallengeGenerator.generateRandomWord(diff, "AR")
            val enWord = AlarmChallengeGenerator.generateRandomWord(diff, "EN")
            assertTrue(arWord.isNotBlank())
            assertTrue(enWord.isNotBlank())
        }
    }

    @Test
    fun randomPatternGeneration_producesValidDistinctNodes() {
        val pattern = AlarmChallengeGenerator.generateRandomPattern(5)
        assertEquals(5, pattern.size)
        assertEquals(5, pattern.toSet().size)
        assertTrue(pattern.all { it in 0..8 })
    }

    @Test
    fun nextTriggerMillis_oneShotPastTimeSchedulesTomorrow() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val alarm = AlarmEntity(hour = 8, minute = 30, repeatDaysBitmask = 0)
        val trigger = AlarmScheduler.computeNextTriggerMillis(alarm, now)
        val triggerCal = Calendar.getInstance().apply { timeInMillis = trigger }

        assertEquals(11, triggerCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, triggerCal.get(Calendar.MINUTE))
    }


    @Test
    fun nextTriggerMillis_repeatingAlarmSkipsUnselectedDays() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 0) // Sunday
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val mondayBit = 1 shl (Calendar.MONDAY - 1)
        val alarm = AlarmEntity(
            hour = 8,
            minute = 30,
            repeatDaysBitmask = mondayBit
        )

        val triggerCal = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, now)
        }

        assertEquals(Calendar.MONDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(11, triggerCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, triggerCal.get(Calendar.MINUTE))
    }

    @Test
    fun nextTriggerMillis_repeatingAlarmUsesNextSelectedDayWhenTodayHasPassed() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 0) // Sunday
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val sundayBit = 1 shl (Calendar.SUNDAY - 1)
        val wednesdayBit = 1 shl (Calendar.WEDNESDAY - 1)
        val alarm = AlarmEntity(
            hour = 8,
            minute = 30,
            repeatDaysBitmask = sundayBit or wednesdayBit
        )

        val triggerCal = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, now)
        }

        assertEquals(Calendar.WEDNESDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(13, triggerCal.get(Calendar.DAY_OF_MONTH))
    }


    @Test
    fun nextTriggerMillis_oneShotFutureTimeStaysOnToday() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val alarm = AlarmEntity(hour = 12, minute = 30, repeatDaysBitmask = 0)
        val triggerCal = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, now)
        }
        assertEquals(10, triggerCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(12, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, triggerCal.get(Calendar.MINUTE))
    }

    @Test
    fun nextTriggerMillis_exactCurrentMinuteMovesToTomorrow() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 8, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val alarm = AlarmEntity(hour = 8, minute = 30, repeatDaysBitmask = 0)
        val triggerCal = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, now)
        }
        assertEquals(11, triggerCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(8, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, triggerCal.get(Calendar.MINUTE))
    }

    @Test
    fun nextTriggerMillis_repeatingAlarmWrapsAcrossWeekBoundary() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 16, 9, 0, 0) // Saturday
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fridayBit = 1 shl (Calendar.FRIDAY - 1)
        val alarm = AlarmEntity(hour = 7, minute = 45, repeatDaysBitmask = fridayBit)
        val triggerCal = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, now)
        }
        assertEquals(Calendar.FRIDAY, triggerCal.get(Calendar.DAY_OF_WEEK))
        assertEquals(22, triggerCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(7, triggerCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, triggerCal.get(Calendar.MINUTE))
    }

    @Test
    fun repeatDaysSummary_formatsEveryday() {
        assertEquals("يومياً", RepeatDays.formatDaysSummary(0b1111111))
        assertEquals("مرة واحدة", RepeatDays.formatDaysSummary(0))
    }
}
