package com.example.data.local

import com.example.alarm.AlarmScheduler
import kotlinx.coroutines.flow.Flow

class AlarmRepository(
    private val alarmDao: AlarmDao,
    private val scheduler: AlarmScheduler
) {
    val allAlarms: Flow<List<AlarmEntity>> = alarmDao.getAllAlarms()
    val recentWakeHistory: Flow<List<WakeHistoryEntity>> = alarmDao.getRecentWakeHistory()
    val allWakeHistory: Flow<List<WakeHistoryEntity>> = alarmDao.getAllWakeHistory()
    val totalWakeupsCount: Flow<Int> = alarmDao.getTotalWakeupsCount()
    val averageChallengeSeconds: Flow<Double?> = alarmDao.getAverageChallengeSeconds()
    val zeroSnoozeCount: Flow<Int> = alarmDao.getZeroSnoozeCount()

    suspend fun getAlarmById(id: Long): AlarmEntity? = alarmDao.getAlarmById(id)

    suspend fun saveAlarm(alarm: AlarmEntity): Long {
        val safeAlarm = alarm.normalizedForStorage()
        val savedId = if (alarm.id == 0L) {
            alarmDao.insertAlarm(safeAlarm)
        } else {
            alarmDao.updateAlarm(safeAlarm)
            alarm.id
        }
        val finalAlarm = safeAlarm.copy(id = savedId)
        scheduler.scheduleAlarm(finalAlarm)
        return savedId
    }

    suspend fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        val clearedSkip = if (!enabled) 0L else alarm.skippedUntilMillis
        alarmDao.setAlarmEnabled(alarm.id, enabled)
        if (!enabled) {
            alarmDao.setSkippedUntil(alarm.id, 0L)
        }
        val updated = alarm.copy(isEnabled = enabled, skippedUntilMillis = clearedSkip)
        scheduler.scheduleAlarm(updated)
    }

    suspend fun skipNextOccurrence(alarm: AlarmEntity) {
        if (alarm.repeatDaysBitmask == 0 || !alarm.isEnabled) return
        val baseAlarm = alarm.copy(skippedUntilMillis = 0L)
        val nextUnSkipped = AlarmScheduler.computeNextTriggerMillis(baseAlarm)
        val skipUntil = nextUnSkipped + 60_000L
        alarmDao.setSkippedUntil(alarm.id, skipUntil)
        scheduler.scheduleAlarm(alarm.copy(skippedUntilMillis = skipUntil))
    }

    suspend fun clearSkipNext(alarm: AlarmEntity) {
        alarmDao.setSkippedUntil(alarm.id, 0L)
        scheduler.scheduleAlarm(alarm.copy(skippedUntilMillis = 0L))
    }

    suspend fun setAllAlarmsEnabled(enabled: Boolean) {
        val alarms = alarmDao.getAllAlarmsOnce()
        alarmDao.setAllAlarmsEnabled(enabled)
        if (!enabled) {
            alarmDao.clearSkipForDisabledAlarms()
        }
        alarms.forEach { alarm ->
            scheduler.scheduleAlarm(
                alarm.copy(
                    isEnabled = enabled,
                    skippedUntilMillis = if (enabled) alarm.skippedUntilMillis else 0L
                )
            )
        }
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) {
        scheduler.cancelAlarm(alarm.id)
        alarmDao.deleteAlarm(alarm)
    }

    suspend fun rescheduleAllEnabled() {
        alarmDao.getEnabledAlarmsOnce().forEach { alarm ->
            scheduler.scheduleAlarm(alarm)
        }
    }

    suspend fun recordWakeHistory(
        alarmLabel: String,
        dismissMethod: String,
        snoozeCount: Int,
        challengeDurationSeconds: Int
    ) {
        alarmDao.insertWakeHistory(
            WakeHistoryEntity(
                alarmLabel = alarmLabel.ifBlank { "منبه الاستيقاظ" },
                dismissMethod = dismissMethod,
                dismissedAtMillis = System.currentTimeMillis(),
                snoozeCount = snoozeCount,
                challengeDurationSeconds = challengeDurationSeconds
            )
        )
    }

    suspend fun clearHistory() {
        alarmDao.clearWakeHistory()
    }
}
