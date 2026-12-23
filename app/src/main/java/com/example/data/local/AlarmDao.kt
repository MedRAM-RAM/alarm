package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC")
    fun getAllAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms")
    suspend fun getAllAlarmsOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getAlarmById(id: Long): AlarmEntity?

    /** Inserts, or replaces the row with the same id; restoring a deleted alarm keeps its id. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: AlarmEntity): Long

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarm(id: Long)

    @Query("SELECT * FROM wake_history ORDER BY dismissedAtMillis DESC")
    fun getAllWakeHistory(): Flow<List<WakeHistoryEntity>>

    @Insert
    suspend fun insertWakeHistory(entry: WakeHistoryEntity)

    @Query("DELETE FROM wake_history")
    suspend fun clearWakeHistory()
}
