package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC")
    fun getAllAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms")
    suspend fun getAllAlarmsOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE isEnabled = 1")
    suspend fun getEnabledAlarmsOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getAlarmById(id: Long): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: AlarmEntity): Long

    @Update
    suspend fun updateAlarm(alarm: AlarmEntity)

    @Delete
    suspend fun deleteAlarm(alarm: AlarmEntity)

    @Query("UPDATE alarms SET isEnabled = :enabled WHERE id = :id")
    suspend fun setAlarmEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE alarms SET isEnabled = :enabled")
    suspend fun setAllAlarmsEnabled(enabled: Boolean)

    @Query("UPDATE alarms SET skippedUntilMillis = 0 WHERE isEnabled = 0")
    suspend fun clearSkipForDisabledAlarms()

    @Query("UPDATE alarms SET skippedUntilMillis = :skippedUntilMillis WHERE id = :id")
    suspend fun setSkippedUntil(id: Long, skippedUntilMillis: Long)

    @Query("SELECT * FROM wake_history ORDER BY dismissedAtMillis DESC LIMIT 50")
    fun getRecentWakeHistory(): Flow<List<WakeHistoryEntity>>

    @Query("SELECT * FROM wake_history ORDER BY dismissedAtMillis DESC")
    fun getAllWakeHistory(): Flow<List<WakeHistoryEntity>>

    @Query("SELECT COUNT(*) FROM wake_history")
    fun getTotalWakeupsCount(): Flow<Int>

    @Query("SELECT AVG(challengeDurationSeconds) FROM wake_history")
    fun getAverageChallengeSeconds(): Flow<Double?>

    @Query("SELECT COUNT(*) FROM wake_history WHERE snoozeCount = 0")
    fun getZeroSnoozeCount(): Flow<Int>

    @Insert
    suspend fun insertWakeHistory(entry: WakeHistoryEntity)

    @Query("DELETE FROM wake_history")
    suspend fun clearWakeHistory()
}
