package com.example.data.local

import com.example.alarm.AlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Calendar

class AlarmRepository(
    private val alarmDao: AlarmDao,
    private val scheduler: AlarmScheduler,
    private val onScheduleChanged: () -> Unit = {}
) {
    val allAlarms: Flow<List<AlarmEntity>> = alarmDao.getAllAlarms()
    val wakeHistory: Flow<List<WakeHistoryEntity>> = alarmDao.getAllWakeHistory()

    // Changes are read-modify-write, and the ringing service may be touching the same row.
    private val lock = Mutex()

    suspend fun getAllAlarmsOnce(): List<AlarmEntity> = alarmDao.getAllAlarmsOnce()

    suspend fun saveAlarm(alarm: AlarmEntity): Long = lock.withLock { store(alarm) }

    /** Rings [minutes] from now and leaves nothing behind in the list; returns the ring time. */
    suspend fun startNap(minutes: Int, method: DismissMethod = DismissMethod.SHAPES): Long = lock.withLock {
        val target = AlarmScheduler.computeQuickNapTargetMillis(minutes = minutes)
        val time = Calendar.getInstance().apply { timeInMillis = target }
        store(
            AlarmEntity(
                hour = time.get(Calendar.HOUR_OF_DAY),
                minute = time.get(Calendar.MINUTE),
                label = "قيلولة",
                dismissMethod = method.name,
                snoozeMinutes = 5,
                soundPreset = SoundPreset.GENTLE_DAWN.name,
                deleteAfterUse = true
            )
        )
        target
    }

    suspend fun toggleAlarm(id: Long, enabled: Boolean) = lock.withLock {
        alarmDao.getAlarmById(id)?.let { switch(it, enabled) }
    }

    suspend fun setAllAlarmsEnabled(enabled: Boolean) = lock.withLock {
        alarmDao.getAllAlarmsOnce().forEach { switch(it, enabled) }
    }

    suspend fun skipNextOccurrence(id: Long) = update(id) {
        if (it.repeatDaysBitmask == 0 || !it.isEnabled) return@update it
        val next = AlarmScheduler.computeNextTriggerMillis(it.copy(skippedUntilMillis = 0L))
        it.copy(skippedUntilMillis = next + 60_000L)
    }

    suspend fun clearSkipNext(id: Long) = update(id) { it.copy(skippedUntilMillis = 0L) }

    suspend fun deleteAlarm(id: Long) = lock.withLock { remove(id) }

    /**
     * Called as the alarm starts to ring. A one-shot is spent here and a repeating alarm gets its
     * next day here, so neither depends on the challenge being solved.
     */
    suspend fun onRinging(id: Long, isSnooze: Boolean): AlarmEntity? = lock.withLock {
        val alarm = alarmDao.getAlarmById(id) ?: return@withLock null
        val ringing = if (isSnooze) {
            alarm.copy(snoozedUntilMillis = 0L)
        } else {
            alarm.copy(isEnabled = alarm.isEnabled && alarm.repeatDaysBitmask != 0, skippedUntilMillis = 0L)
                .withoutSnooze()
        }
        store(ringing)
        ringing
    }

    suspend fun snooze(id: Long) = update(id) {
        it.copy(
            snoozedUntilMillis = AlarmScheduler.computeSnoozeTargetMillis(snoozeMinutes = it.snoozeMinutes),
            snoozeCount = it.snoozeCount + 1
        )
    }

    /** Ends the ring or its pending snooze. [challengeSeconds] is null when nobody solved the challenge. */
    suspend fun finish(alarm: AlarmEntity, challengeSeconds: Int? = null) = lock.withLock {
        alarmDao.getAlarmById(alarm.id)?.let {
            if (it.deleteAfterUse) remove(it.id) else store(it.withoutSnooze())
        }
        if (challengeSeconds != null) {
            alarmDao.insertWakeHistory(
                WakeHistoryEntity(
                    alarmLabel = alarm.label.ifBlank { "منبه الاستيقاظ" },
                    dismissMethod = alarm.dismissMethod,
                    dismissedAtMillis = System.currentTimeMillis(),
                    snoozeCount = alarm.snoozeCount,
                    challengeDurationSeconds = challengeSeconds
                )
            )
        }
    }

    /**
     * Hands every pending ring back to AlarmManager, which forgets them on reboot and force-stop.
     * A ring that is only minutes late still goes off; returns the alarms that are past waking up for.
     */
    suspend fun rescheduleAll(nowMillis: Long = System.currentTimeMillis()): List<AlarmEntity> = lock.withLock {
        val tooLate = nowMillis - LATE_RING_WINDOW_MILLIS
        alarmDao.getAllAlarmsOnce().filter { alarm ->
            val ringLost = alarm.isEnabled && alarm.nextTriggerMillis in 1 until tooLate
            val snoozeLost = alarm.snoozedUntilMillis in 1 until tooLate
            val current = if (snoozeLost) alarm.withoutSnooze() else alarm
            when {
                ringLost && alarm.repeatDaysBitmask == 0 ->
                    if (alarm.deleteAfterUse) remove(alarm.id) else store(current.copy(isEnabled = false))
                alarm.isEnabled && alarm.nextTriggerMillis in tooLate..nowMillis ->
                    scheduler.schedule(alarm.id, alarm.nextTriggerMillis)
                else -> store(current)
            }
            ringLost || snoozeLost
        }
    }

    suspend fun clearHistory() = alarmDao.clearWakeHistory()

    private suspend fun update(id: Long, change: (AlarmEntity) -> AlarmEntity) {
        lock.withLock { alarmDao.getAlarmById(id)?.let { store(change(it)) } }
    }

    /** The one place that writes an alarm, so the stored row and AlarmManager cannot disagree. */
    private suspend fun store(alarm: AlarmEntity): Long {
        val safe = alarm.normalizedForStorage()
        val next = if (safe.isEnabled) AlarmScheduler.computeNextTriggerMillis(safe) else 0L
        val created = if (safe.id == 0L) System.currentTimeMillis() else safe.createdAt
        val id = alarmDao.insertAlarm(safe.copy(nextTriggerMillis = next, createdAt = created))
        if (next > 0L) scheduler.schedule(id, next) else scheduler.cancel(id)
        if (safe.snoozedUntilMillis > 0L) {
            scheduler.scheduleSnooze(id, safe.snoozedUntilMillis)
        } else {
            scheduler.cancelSnooze(id)
        }
        onScheduleChanged()
        return id
    }

    private suspend fun remove(id: Long) {
        scheduler.cancel(id)
        scheduler.cancelSnooze(id)
        alarmDao.deleteAlarm(id)
        onScheduleChanged()
    }

    private suspend fun switch(alarm: AlarmEntity, enabled: Boolean) {
        when {
            enabled && alarm.isEnabled -> Unit
            !enabled && alarm.deleteAfterUse -> remove(alarm.id)
            else -> store(alarm.copy(isEnabled = enabled, skippedUntilMillis = 0L).withoutSnooze())
        }
    }

    private fun AlarmEntity.withoutSnooze() = copy(snoozedUntilMillis = 0L, snoozeCount = 0)

    private companion object {
        const val LATE_RING_WINDOW_MILLIS = 10 * 60_000L
    }
}
