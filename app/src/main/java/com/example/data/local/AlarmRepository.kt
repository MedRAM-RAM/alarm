package com.example.data.local

import com.example.alarm.AlarmScheduler
import kotlinx.coroutines.flow.Flow

class AlarmRepository(
    private val alarmDao: AlarmDao,
    private val scheduler: AlarmScheduler
) {
    val allAlarms: Flow<List<AlarmEntity>> = alarmDao.getAllAlarms()
    val recentWakeHistory: Flow<List<WakeHistoryEntity>> = alarmDao.getRecentWakeHistory()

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
        alarmDao.setAlarmEnabled(alarm.id, enabled)
        val updated = alarm.copy(isEnabled = enabled)
        scheduler.scheduleAlarm(updated)
    }

    suspend fun setAllAlarmsEnabled(enabled: Boolean) {
        val alarms = alarmDao.getAllAlarmsOnce()
        alarmDao.setAllAlarmsEnabled(enabled)
        alarms.forEach { alarm ->
            scheduler.scheduleAlarm(alarm.copy(isEnabled = enabled))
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
