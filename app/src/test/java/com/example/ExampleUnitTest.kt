package com.example

import com.example.alarm.AlarmChallengeGenerator
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.RepeatDays
import com.example.data.local.WordDifficulty
import com.example.data.local.PatternMode
import com.example.data.local.SoundPreset
import com.example.data.local.WakeHistoryEntity
import com.example.data.weather.HourlyWeatherSlot
import com.example.data.weather.WeatherUiModel
import com.example.ui.AlarmListFilter
import com.example.ui.computeWakeStats
import com.example.ui.filteredBy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun alarmFilter_allReturnsEveryAlarm() {
        val alarms = listOf(
            AlarmEntity(id = 1, hour = 6, minute = 0, isEnabled = true),
            AlarmEntity(id = 2, hour = 7, minute = 0, isEnabled = false)
        )
        assertEquals(alarms, alarms.filteredBy(AlarmListFilter.ALL))
    }

    @Test
    fun alarmFilter_enabledReturnsOnlyEnabledAlarms() {
        val alarms = listOf(
            AlarmEntity(id = 1, hour = 6, minute = 0, isEnabled = true),
            AlarmEntity(id = 2, hour = 7, minute = 0, isEnabled = false),
            AlarmEntity(id = 3, hour = 8, minute = 0, isEnabled = true)
        )
        assertEquals(listOf(alarms[0], alarms[2]), alarms.filteredBy(AlarmListFilter.ENABLED))
    }

    @Test
    fun alarmFilter_disabledReturnsOnlyDisabledAlarms() {
        val alarms = listOf(
            AlarmEntity(id = 1, hour = 6, minute = 0, isEnabled = true),
            AlarmEntity(id = 2, hour = 7, minute = 0, isEnabled = false)
        )
        assertEquals(listOf(alarms[1]), alarms.filteredBy(AlarmListFilter.DISABLED))
    }

    @Test
    fun alarmFilter_emptyInputRemainsEmptyForEveryMode() {
        AlarmListFilter.entries.forEach { filter ->
            assertTrue(emptyList<AlarmEntity>().filteredBy(filter).isEmpty())
        }
    }

    @Test
    fun customPattern_ignoresInvalidAndDuplicateNodes() {
        val alarm = AlarmEntity(
            hour = 6,
            minute = 0,
            customPattern = "0, 1, 1, 12, -1, bad, 8"
        )
        assertEquals(listOf(0, 1, 8), alarm.getCustomPatternList())
    }

    @Test
    fun invalidDismissMethodFallsBackToWordChallenge() {
        val alarm = AlarmEntity(hour = 6, minute = 0, dismissMethod = "UNKNOWN_METHOD")
        assertEquals(com.example.data.local.DismissMethod.WORD, alarm.getDismissMethodEnum())
    }

    @Test
    fun invalidSoundPresetFallsBackToDefaultAlarm() {
        val alarm = AlarmEntity(hour = 6, minute = 0, soundPreset = "UNKNOWN_SOUND")
        assertEquals(SoundPreset.DEFAULT_ALARM, alarm.getSoundPresetEnum())
    }

    @Test
    fun repeatDaysToggleCanSelectAndDeselectSameDay() {
        val initiallyEmpty = 0
        val selectedSunday = RepeatDays.toggleDay(initiallyEmpty, Calendar.SUNDAY)
        assertTrue(RepeatDays.isDaySelected(selectedSunday, Calendar.SUNDAY))
        assertEquals(initiallyEmpty, RepeatDays.toggleDay(selectedSunday, Calendar.SUNDAY))
    }

    @Test
    fun formatTime12Hour_handlesMidnightAndNoon() {
        assertEquals("12:05" to "ص", AlarmScheduler.formatTime12Hour(0, 5))
        assertEquals("12:05" to "م", AlarmScheduler.formatTime12Hour(12, 5))
    }


    @Test
    fun randomPatternGeneration_respectsEverySupportedLength() {
        for (length in 4..7) {
            val pattern = AlarmChallengeGenerator.generateRandomPattern(length)
            assertEquals(length, pattern.size)
            assertEquals(length, pattern.toSet().size)
            assertTrue(pattern.all { it in 0..8 })
        }
    }

    @Test
    fun repeatDaysSummary_formatsWeekendAndWorkdays() {
        val weekdays = (1 shl (Calendar.SUNDAY - 1)) or
            (1 shl (Calendar.MONDAY - 1)) or
            (1 shl (Calendar.TUESDAY - 1)) or
            (1 shl (Calendar.WEDNESDAY - 1)) or
            (1 shl (Calendar.THURSDAY - 1))
        val weekend = (1 shl (Calendar.FRIDAY - 1)) or
            (1 shl (Calendar.SATURDAY - 1))
        assertEquals("أيام العمل (أحد - خميس)", RepeatDays.formatDaysSummary(weekdays))
        assertEquals("نهاية الأسبوع", RepeatDays.formatDaysSummary(weekend))
    }

    @Test
    fun patternMiddleNode_detectsSkippedCenterNode() {
        assertEquals(1, AlarmChallengeGenerator.middleNodeIfAny(0, 2))
        assertEquals(4, AlarmChallengeGenerator.middleNodeIfAny(0, 8))
        assertEquals(null, AlarmChallengeGenerator.middleNodeIfAny(0, 1))
    }

    @Test
    fun remainingTimeForPastTriggerNeverShowsNegativeDuration() {
        val now = System.currentTimeMillis()
        assertEquals("بعد أقل من دقيقة", AlarmScheduler.formatRemainingTimeAr(now - 60_000L, now))
    }


    @Test
    fun quickNap_roundsUpPartialMinuteToAvoidEarlyAlarm() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 30)
            set(Calendar.MILLISECOND, 500)
        }.timeInMillis
        val target = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeQuickNapTargetMillis(now, 15)
        }
        assertEquals(10, target.get(Calendar.HOUR_OF_DAY))
        assertEquals(16, target.get(Calendar.MINUTE))
        assertEquals(0, target.get(Calendar.SECOND))
    }

    @Test
    fun quickNap_exactMinuteKeepsRequestedDuration() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val target = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeQuickNapTargetMillis(now, 15)
        }
        assertEquals(10, target.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, target.get(Calendar.MINUTE))
    }


    @Test
    fun snooze_zeroOrNegativeDurationIsClampedToOneMinute() {
        val now = 1_000_000L
        assertEquals(now + 60_000L, AlarmScheduler.computeSnoozeTargetMillis(now, 0))
        assertEquals(now + 60_000L, AlarmScheduler.computeSnoozeTargetMillis(now, -5))
    }

    @Test
    fun snooze_positiveDurationUsesRequestedMinutes() {
        val now = 1_000_000L
        assertEquals(now + 10 * 60_000L, AlarmScheduler.computeSnoozeTargetMillis(now, 10))
    }


    @Test
    fun weatherConditionMapper_handlesClearCloudyAndStormCodes() {
        assertEquals("سماء صافية", com.example.data.weather.WmoWeatherMapper.toArabicCondition(0))
        assertEquals("غائم جزئياً", com.example.data.weather.WmoWeatherMapper.toArabicCondition(2))
        assertEquals("عاصفة رعدية", com.example.data.weather.WmoWeatherMapper.toArabicCondition(95))
    }

    @Test
    fun weatherConditionMapper_usesSafeFallbackForUnknownCodes() {
        assertEquals("معتدل", com.example.data.weather.WmoWeatherMapper.toArabicCondition(-1))
        assertEquals("معتدل", com.example.data.weather.WmoWeatherMapper.toArabicCondition(999))
    }


    @Test
    fun alarmNormalization_clampsTimeAndSnoozeAndTrimsLabel() {
        val normalized = AlarmEntity(
            hour = 27,
            minute = -4,
            label = "  Morning alarm with a long name  ",
            snoozeMinutes = 0
        ).normalizedForStorage()

        assertEquals(23, normalized.hour)
        assertEquals(0, normalized.minute)
        assertEquals("Morning alarm with a long name", normalized.label)
        assertEquals(1, normalized.snoozeMinutes)
    }

    @Test
    fun alarmNormalization_removesInvalidRepeatBitsAndFallsBackToSafeEnums() {
        val normalized = AlarmEntity(
            hour = 8,
            minute = 30,
            repeatDaysBitmask = -1,
            dismissMethod = "UNKNOWN",
            wordDifficulty = "UNKNOWN",
            patternMode = "UNKNOWN",
            soundPreset = "UNKNOWN"
        ).normalizedForStorage()

        assertEquals(0b1111111, normalized.repeatDaysBitmask)
        assertEquals(DismissMethod.WORD.name, normalized.dismissMethod)
        assertEquals(WordDifficulty.MEDIUM.name, normalized.wordDifficulty)
        assertEquals(PatternMode.RANDOM_TRACE.name, normalized.patternMode)
        assertEquals(SoundPreset.DEFAULT_ALARM.name, normalized.soundPreset)
    }

    @Test
    fun alarmNormalization_repairsInvalidCustomPatternAndLimitsLabelLength() {
        val normalized = AlarmEntity(
            hour = 6,
            minute = 0,
            label = "x".repeat(100),
            customPattern = "1,1,99"
        ).normalizedForStorage()

        assertEquals("0,1,2,4,6", normalized.customPattern)
        assertEquals(60, normalized.label.length)
    }

    @Test
    fun alarmNormalization_preservesValidCustomPattern() {
        val normalized = AlarmEntity(
            hour = 6,
            minute = 0,
            customPattern = "0, 2, 4, 6, 8"
        ).normalizedForStorage()

        assertEquals("0,2,4,6,8", normalized.customPattern)
    }

    @Test
    fun nextTriggerMillis_respectsSkippedUntilForRepeatingAlarm() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 5, 0, 0) // Sunday 05:00
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val todayTrigger = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 10, 6, 30, 0) // Sunday 06:30
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val alarm = AlarmEntity(
            hour = 6,
            minute = 30,
            repeatDaysBitmask = 0b1111111,
            skippedUntilMillis = todayTrigger + 60_000L
        )
        assertTrue(alarm.isNextOccurrenceSkipped(now))
        assertFalse(alarm.isNextOccurrenceSkipped(todayTrigger + 120_000L))

        val scheduledCal = Calendar.getInstance().apply {
            timeInMillis = AlarmScheduler.computeNextTriggerMillis(alarm, now)
        }
        assertEquals(11, scheduledCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(6, scheduledCal.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, scheduledCal.get(Calendar.MINUTE))
    }

    @Test
    fun alarmNormalization_clampsMaxSnoozesAndSkippedTimestamp() {
        val low = AlarmEntity(hour = 6, minute = 0, maxSnoozes = -2, skippedUntilMillis = -500L).normalizedForStorage()
        val high = AlarmEntity(hour = 6, minute = 0, maxSnoozes = 99).normalizedForStorage()

        assertEquals(0, low.maxSnoozes)
        assertEquals(0L, low.skippedUntilMillis)
        assertEquals(10, high.maxSnoozes)
    }

    @Test
    fun weatherForecastForTimestamp_roundsHalfHourAndReturnsMatchingSlot() {
        val weather = WeatherUiModel(
            cityName = "الرياض",
            temperatureC = 25.0,
            feelsLikeC = 25.0,
            weatherCode = 0,
            conditionAr = "سماء صافية",
            highC = 30.0,
            lowC = 18.0,
            windKmh = 10.0,
            humidityPercent = 30,
            hourlySlots = listOf(
                HourlyWeatherSlot("2026-05-11T06:00", 19.5, 1),
                HourlyWeatherSlot("2026-05-11T07:00", 21.0, 0)
            ),
            updatedMillis = 0L
        )

        val triggerAt0630 = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 11, 6, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val matched = weather.forecastForTimestamp(triggerAt0630)
        assertEquals(21.0, matched?.temperatureC ?: -1.0, 0.01)

        val missingDay = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        assertNull(weather.forecastForTimestamp(missingDay))
    }

    @Test
    fun computeWakeStats_calculatesStreakAndLast7Days() {
        val dayMs = 24 * 60 * 60 * 1000L
        val todayNoon = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val history = listOf(
            WakeHistoryEntity(1, "فجر", "WORD", todayNoon, 0, 12),
            WakeHistoryEntity(2, "عمل", "PATTERN", todayNoon - dayMs, 1, 18),
            WakeHistoryEntity(3, "فجر", "WORD", todayNoon - 2 * dayMs, 0, 10),
            WakeHistoryEntity(4, "قديم", "SLIDE", todayNoon - 4 * dayMs, 0, 8)
        )
        val stats = computeWakeStats(
            history = history,
            totalCount = 4,
            avgSeconds = 12.0,
            zeroSnoozeCount = 3,
            nowMillis = todayNoon
        )
        assertEquals(3, stats.currentStreakDays)
        assertEquals(7, stats.last7Days.size)
        assertEquals(1, stats.last7Days.last().count)
        assertEquals(4, stats.totalWakeups)
        assertEquals(3, stats.zeroSnoozeCount)
    }

}
