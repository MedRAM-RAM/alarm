package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.FajrAlarmApplication
import com.example.alarm.AlarmReceiver
import com.example.alarm.AlarmRingingService
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmRepository
import com.example.data.local.DismissMethod
import com.example.data.local.RepeatDays
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.UserPrefsState
import com.example.data.local.WakeHistoryEntity
import com.example.update.AppUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

data class NextAlarmInfo(
    val alarm: AlarmEntity,
    val triggerMillis: Long,
    val timeText: String,
    val periodText: String,
    val remainingText: String
)

data class DailyWakeBar(
    val dayLabel: String,
    val count: Int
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
    val cal = Calendar.getInstance()
    history.forEach { entry ->
        cal.timeInMillis = entry.dismissedAtMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val dayEpoch = cal.timeInMillis
        dayCounts[dayEpoch] = (dayCounts[dayEpoch] ?: 0) + 1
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
        DailyWakeBar(dayLabel = label, count = dayCounts[dayStart] ?: 0)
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
    private val userPrefsRepo: UserPreferencesRepository
) : AndroidViewModel(application) {

    val userPrefs: StateFlow<UserPrefsState> = userPrefsRepo.userPrefs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPrefsState())

    val alarms: StateFlow<List<AlarmEntity>> = alarmRepository.allAlarms
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wakeHistory: StateFlow<List<WakeHistoryEntity>> = alarmRepository.recentWakeHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wakeStats: StateFlow<WakeStatsUiModel> = combine(
        alarmRepository.allWakeHistory,
        alarmRepository.totalWakeupsCount,
        alarmRepository.averageChallengeSeconds,
        alarmRepository.zeroSnoozeCount
    ) { allHistory, totalCount, avgSeconds, zeroSnooze ->
        computeWakeStats(
            history = allHistory,
            totalCount = totalCount,
            avgSeconds = avgSeconds,
            zeroSnoozeCount = zeroSnooze
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), WakeStatsUiModel())

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())

    val nextAlarmInfo: StateFlow<NextAlarmInfo?> = combine(alarms, _nowMillis) { list, now ->
        val enabled = list.filter { it.isEnabled }
        if (enabled.isEmpty()) return@combine null
        val best = enabled
            .map { it to AlarmScheduler.computeNextTriggerMillis(it, now) }
            .minByOrNull { it.second }
            ?: return@combine null

        val (timeStr, periodStr) = AlarmScheduler.formatTime12Hour(best.first.hour, best.first.minute)
        NextAlarmInfo(
            alarm = best.first,
            triggerMillis = best.second,
            timeText = timeStr,
            periodText = periodStr,
            remainingText = AlarmScheduler.formatRemainingTimeAr(best.second, now)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        startClockTicker()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                _nowMillis.value = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }

    fun setAutoUpdatesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPrefsRepo.setAutoUpdatesEnabled(enabled)
            if (enabled) AppUpdater.schedule(getApplication()) else AppUpdater.cancel(getApplication())
        }
    }

    fun setBetaUpdatesEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPrefsRepo.setBetaUpdatesEnabled(enabled)
            if (userPrefs.value.autoUpdatesEnabled) AppUpdater.schedule(getApplication())
        }
    }

    fun checkForUpdatesNow(forceRedownload: Boolean = false) {
        AppUpdater.checkNow(getApplication(), forceRedownload = forceRedownload)
    }

    fun saveAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            alarmRepository.saveAlarm(alarm)
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            alarmRepository.toggleAlarm(alarm, enabled)
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun skipNextAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            alarmRepository.skipNextOccurrence(alarm)
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun clearSkipNext(alarm: AlarmEntity) {
        viewModelScope.launch {
            alarmRepository.clearSkipNext(alarm)
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun deleteAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            alarmRepository.deleteAlarm(alarm)
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun setAllAlarmsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            alarmRepository.setAllAlarmsEnabled(enabled)
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun duplicateAlarm(alarm: AlarmEntity) {
        viewModelScope.launch {
            val duplicateLabel = if (alarm.label.isBlank()) {
                "نسخة من المنبه"
            } else {
                "نسخة من " + alarm.label
            }
            alarmRepository.saveAlarm(
                alarm.copy(
                    id = 0L,
                    label = duplicateLabel,
                    isEnabled = false,
                    createdAt = System.currentTimeMillis()
                )
            )
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun scheduleQuickNap(minutes: Int, method: DismissMethod) {
        viewModelScope.launch {
            val cal = Calendar.getInstance().apply {
                timeInMillis = AlarmScheduler.computeQuickNapTargetMillis(
                    nowMillis = System.currentTimeMillis(),
                    minutes = minutes
                )
            }
            val napAlarm = AlarmEntity(
                hour = cal.get(Calendar.HOUR_OF_DAY),
                minute = cal.get(Calendar.MINUTE),
                label = "قيلولة $minutes دقيقة",
                isEnabled = true,
                repeatDaysBitmask = 0,
                dismissMethod = method.name,
                snoozeMinutes = 5
            )
            alarmRepository.saveAlarm(napAlarm)
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun createAlarmAt(hour: Int, minute: Int, label: String, method: DismissMethod) {
        viewModelScope.launch {
            alarmRepository.saveAlarm(
                AlarmEntity(
                    hour = hour,
                    minute = minute,
                    label = label,
                    isEnabled = true,
                    dismissMethod = method.name
                )
            )
            _nowMillis.value = System.currentTimeMillis()
        }
    }

    fun testAlarmNow(alarm: AlarmEntity) {
        val context = getApplication<Application>()
        val intent = Intent(context, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_TEST_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarm.id)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            userPrefsRepo.setDarkTheme(isDark)
        }
    }

    fun setWordLanguage(language: String) {
        viewModelScope.launch {
            userPrefsRepo.setWordLanguage(language)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            alarmRepository.clearHistory()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: androidx.lifecycle.viewmodel.CreationExtras
            ): T {
                val app = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as FajrAlarmApplication
                return AlarmViewModel(
                    application = app,
                    alarmRepository = app.container.alarmRepository,
                    userPrefsRepo = app.container.userPreferencesRepository
                ) as T
            }
        }
    }
}
