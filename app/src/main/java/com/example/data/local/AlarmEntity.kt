package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val label: String = "",
    val isEnabled: Boolean = true,
    val repeatDaysBitmask: Int = 0,
    val dismissMethod: String = DismissMethod.WORD.name,
    val wordDifficulty: String = WordDifficulty.MEDIUM.name,
    val patternMode: String = PatternMode.RANDOM_TRACE.name,
    val customPattern: String = "0,1,2,4,6",
    val snoozeMinutes: Int = 10,
    val maxSnoozes: Int = 3, // 0 means unlimited
    val skippedUntilMillis: Long = 0L,
    val vibrate: Boolean = true,
    val gradualVolume: Boolean = true,
    val soundPreset: String = SoundPreset.DEFAULT_ALARM.name,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun getDismissMethodEnum(): DismissMethod =
        runCatching { DismissMethod.valueOf(dismissMethod) }.getOrDefault(DismissMethod.WORD)

    fun getWordDifficultyEnum(): WordDifficulty =
        runCatching { WordDifficulty.valueOf(wordDifficulty) }.getOrDefault(WordDifficulty.MEDIUM)

    fun getPatternModeEnum(): PatternMode =
        runCatching { PatternMode.valueOf(patternMode) }.getOrDefault(PatternMode.RANDOM_TRACE)

    fun getSoundPresetEnum(): SoundPreset =
        runCatching { SoundPreset.valueOf(soundPreset) }.getOrDefault(SoundPreset.DEFAULT_ALARM)

    fun getCustomPatternList(): List<Int> =
        customPattern.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 0..8 }.distinct().take(9)

    fun isNextOccurrenceSkipped(nowMillis: Long = System.currentTimeMillis()): Boolean =
        repeatDaysBitmask != 0 && skippedUntilMillis > nowMillis

    /**
     * Sanitizes values at the persistence boundary so malformed or legacy data
     * cannot create invalid alarm times or challenge settings.
     */
    fun normalizedForStorage(): AlarmEntity {
        val safePattern = getCustomPatternList()
            .takeIf { it.size >= 4 }
            ?.joinToString(",")
            ?: "0,1,2,4,6"
        return copy(
            hour = hour.coerceIn(0, 23),
            minute = minute.coerceIn(0, 59),
            label = label.trim().take(60),
            repeatDaysBitmask = repeatDaysBitmask and 0b1111111,
            dismissMethod = getDismissMethodEnum().name,
            wordDifficulty = getWordDifficultyEnum().name,
            patternMode = getPatternModeEnum().name,
            customPattern = safePattern,
            snoozeMinutes = snoozeMinutes.coerceIn(1, 60),
            maxSnoozes = maxSnoozes.coerceIn(0, 10),
            skippedUntilMillis = skippedUntilMillis.coerceAtLeast(0L),
            soundPreset = getSoundPresetEnum().name
        )
    }
}

@Entity(tableName = "wake_history")
data class WakeHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val alarmLabel: String,
    val dismissMethod: String,
    val dismissedAtMillis: Long,
    val snoozeCount: Int,
    val challengeDurationSeconds: Int
)
