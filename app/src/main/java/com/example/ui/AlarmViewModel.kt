package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.FajrAlarmApplication
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmRepository
import com.example.data.local.ClockFace
import com.example.data.local.DismissMethod
import com.example.data.local.Look
import com.example.data.local.PrayerPlace
import com.example.data.local.RepeatDays
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefsState
import com.example.data.local.WakeHistoryEntity
import com.example.data.local.WidgetGround
import com.example.update.AppUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class DailyWakeBar(
    val dayLabel: String,
    val count: Int,
    /** Minute of the day of the first wake-up, null on a day without one. */
    val firstMinute: Int? = null
)

data class WakeStatsUiModel(
    val totalWakeups: Int = 0,
    val avgSolveSeconds: Int = 0,
    val zeroSnoozeCount: Int = 0,
    val currentStreakDays: Int = 0,
    val last7Days: List<DailyWakeBar> = emptyList()
)

fun computeWakeStats(
    history: List<WakeHistoryEntity>,
    totalCount: Int,
    avgSeconds: Double?,
    zeroSnoozeCount: Int,
    nowMillis: Long = System.currentTimeMillis()
): WakeStatsUiModel {
    val dayCounts = mutableMapOf<Long, Int>()
    val firstMinutes = mutableMapOf<Long, Int>()
    val cal = Calendar.getInstance()
    history.forEach { entry ->
        cal.timeInMillis = entry.dismissedAtMillis
        val minute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayEpoch = cal.timeInMillis
        dayCounts[dayEpoch] = (dayCounts[dayEpoch] ?: 0) + 1
        firstMinutes[dayEpoch] = minOf(firstMinutes[dayEpoch] ?: minute, minute)
    }

    cal.timeInMillis = nowMillis
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val todayStart = cal.timeInMillis
    var streak = 0
    cal.timeInMillis = todayStart
    if (!dayCounts.containsKey(todayStart)) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    while (dayCounts.containsKey(cal.timeInMillis)) {
        streak += 1
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }

    val bars = (6 downTo 0).map { daysAgo ->
        cal.timeInMillis = todayStart
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        val dayStart = cal.timeInMillis
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val label = RepeatDays.dayNamesShortAr.firstOrNull { it.first == dayOfWeek }?.second ?: ""
        DailyWakeBar(dayLabel = label, count = dayCounts[dayStart] ?: 0, firstMinute = firstMinutes[dayStart])
    }

    return WakeStatsUiModel(
        totalWakeups = totalCount,
        avgSolveSeconds = avgSeconds?.toInt() ?: 0,
        zeroSnoozeCount = zeroSnoozeCount,
        currentStreakDays = streak,
        last7Days = bars
    )
}

class AlarmViewModel(
    application: Application,
    private val alarmRepository: AlarmRepository,
    private val userPrefsRepo: UserPreferencesRepository,
    /** Outlives the screen: a save must reach AlarmManager even if the app is closed right after it. */
    private val writeScope: CoroutineScope
) : AndroidViewModel(application) {

    /** Null until the first read, so a page never flashes its empty state. */
    val alarms: StateFlow<List<AlarmEntity>?> = alarmRepository.allAlarms.whileVisible(null)
    val wakeHistory: StateFlow<List<WakeHistoryEntity>?> = alarmRepository.wakeHistory.whileVisible(null)
    val userPrefs: StateFlow<UserPrefsState?> = userPrefsRepo.userPrefs.whileVisible(null)

    val prayerPlace: StateFlow<PrayerPlace?> = alarmRepository.prayerPlace

    private fun <T> Flow<T>.whileVisible(initial: T) =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), initial)

    fun saveAlarm(alarm: AlarmEntity) = launch { alarmRepository.saveAlarm(alarm) }

    fun toggleAlarm(id: Long, enabled: Boolean) = launch { alarmRepository.toggleAlarm(id, enabled) }

    fun setAllAlarmsEnabled(enabled: Boolean) = launch { alarmRepository.setAllAlarmsEnabled(enabled) }

    fun skipNextAlarm(id: Long) = launch { alarmRepository.skipNextOccurrence(id) }

    fun clearSkipNext(id: Long) = launch { alarmRepository.clearSkipNext(id) }

    fun cancelSnooze(alarm: AlarmEntity) = launch { alarmRepository.finish(alarm) }

    fun deleteAlarm(id: Long) = launch { alarmRepository.deleteAlarm(id) }

    /** The copy starts switched off: two alarms at the same minute are rarely meant to stay that way. */
    fun duplicateAlarm(alarm: AlarmEntity) = launch {
        alarmRepository.saveAlarm(
            alarm.copy(
                id = 0L,
                label = if (alarm.label.isBlank()) "" else "نسخة من ${alarm.label}",
                isEnabled = false,
                snoozedUntilMillis = 0L,
                snoozeCount = 0,
                skippedUntilMillis = 0L,
                deleteAfterUse = false
            )
        )
    }

    fun startNap(minutes: Int, method: DismissMethod) = launch { alarmRepository.startNap(minutes, method) }

    fun clearHistory() = launch { alarmRepository.clearHistory() }

    fun setThemeMode(mode: ThemeMode) = launch { userPrefsRepo.setThemeMode(mode) }

    fun setLook(look: Look) = launch { userPrefsRepo.setLook(look) }

    fun setClockFace(face: ClockFace) = launch { userPrefsRepo.setClockFace(face) }

    fun setWidgetLook(look: Look?) = launch { userPrefsRepo.setWidgetLook(look) }

    fun setWidgetTheme(mode: ThemeMode) = launch { userPrefsRepo.setWidgetTheme(mode) }

    fun setWidgetGround(ground: WidgetGround) = launch { userPrefsRepo.setWidgetGround(ground) }

    fun setAnimationsEnabled(enabled: Boolean) = launch { userPrefsRepo.setAnimationsEnabled(enabled) }

    fun setWatchAlertsEnabled(enabled: Boolean) = launch { userPrefsRepo.setWatchAlertsEnabled(enabled) }

    fun setPrayerPlace(place: PrayerPlace) = launch { alarmRepository.setPrayerPlace(place) }

    fun setWordLanguage(language: String) = launch { userPrefsRepo.setWordLanguage(language) }

    fun setAutoUpdatesEnabled(enabled: Boolean) = launch {
        userPrefsRepo.setAutoUpdatesEnabled(enabled)
        if (enabled) AppUpdater.schedule(getApplication()) else AppUpdater.cancel(getApplication())
    }

    fun setBetaUpdatesEnabled(enabled: Boolean) = launch { userPrefsRepo.setBetaUpdatesEnabled(enabled) }

    private fun launch(block: suspend () -> Unit) {
        writeScope.launch { block() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: CreationExtras
            ): T {
                val app = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as FajrAlarmApplication
                return AlarmViewModel(
                    application = app,
                    alarmRepository = app.container.alarmRepository,
                    userPrefsRepo = app.container.userPreferencesRepository,
                    writeScope = app.container.scope
                ) as T
            }
        }
    }
}
