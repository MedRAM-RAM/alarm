package com.example.ui

import android.annotation.SuppressLint
import android.app.Application
import android.content.Intent
import android.location.Geocoder
import android.os.Build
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
import com.example.data.weather.CityPreset
import com.example.data.weather.WeatherRepository
import com.example.data.weather.WeatherUiModel
import com.example.data.weather.WmoWeatherMapper
import com.example.update.AppUpdater
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.Locale

data class NextAlarmInfo(
    val alarm: AlarmEntity,
    val triggerMillis: Long,
    val timeText: String,
    val periodText: String,
    val remainingText: String
)

sealed interface WeatherLoadState {
    data object Loading : WeatherLoadState
    data class Success(val data: WeatherUiModel) : WeatherLoadState
    data class Error(val message: String, val fallback: WeatherUiModel? = null) : WeatherLoadState
}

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
    // Compute consecutive wake-up streak ending today (or yesterday if not yet woken today)
    var streak = 0
    cal.timeInMillis = todayStart
    if (!dayCounts.containsKey(todayStart)) {
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }
    while (dayCounts.containsKey(cal.timeInMillis)) {
        streak += 1
        cal.add(Calendar.DAY_OF_YEAR, -1)
    }

    // Build last 7 days histogram from oldest to today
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
    private val weatherRepository: WeatherRepository,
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

    private val _weatherState = MutableStateFlow<WeatherLoadState>(WeatherLoadState.Loading)
    private var weatherRequestGeneration = 0L
    val weatherState: StateFlow<WeatherLoadState> = _weatherState.asStateFlow()

    private val _citySearchResults = MutableStateFlow<List<CityPreset>>(emptyList())
    val citySearchResults: StateFlow<List<CityPreset>> = _citySearchResults.asStateFlow()

    private val _isSearchingCities = MutableStateFlow(false)
    val isSearchingCities: StateFlow<Boolean> = _isSearchingCities.asStateFlow()
    private var citySearchJob: Job? = null

    init {
        startClockTicker()
        loadInitialWeather()
    }

    private fun startClockTicker() {
        viewModelScope.launch {
            while (true) {
                _nowMillis.value = System.currentTimeMillis()
                delay(15_000L)
            }
        }
    }

    private fun loadInitialWeather() {
        viewModelScope.launch {
            val prefs = userPrefsRepo.userPrefs.first()
            val cachedModel = buildCachedWeather(prefs)
            if (cachedModel != null) {
                _weatherState.value = WeatherLoadState.Success(cachedModel)
            }
            refreshWeather(prefs.cityName, prefs.latitude, prefs.longitude)
        }
    }

    private fun buildCachedWeather(prefs: UserPrefsState): WeatherUiModel? {
        val temp = prefs.cachedTempC ?: return null
        val code = prefs.cachedWeatherCode ?: 0
        return WeatherUiModel(
            cityName = prefs.cityName,
            temperatureC = temp,
            feelsLikeC = prefs.cachedFeelsLikeC ?: temp,
            weatherCode = code,
            conditionAr = WmoWeatherMapper.toArabicCondition(code),
            highC = prefs.cachedHighC,
            lowC = prefs.cachedLowC,
            windKmh = prefs.cachedWindKmh,
            humidityPercent = prefs.cachedHumidity,
            updatedMillis = prefs.cachedUpdatedMillis ?: System.currentTimeMillis(),
            isFromCache = true
        )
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

    fun checkForUpdatesNow() {
        AppUpdater.checkNow(getApplication())
    }

    fun refreshCurrentWeather() {
        viewModelScope.launch {
            val prefs = userPrefs.value
            refreshWeather(prefs.cityName, prefs.latitude, prefs.longitude)
        }
    }

    private suspend fun refreshWeather(cityName: String, lat: Double, lon: Double) {
        val requestGeneration = ++weatherRequestGeneration
        val existingSuccess = (_weatherState.value as? WeatherLoadState.Success)?.data
            ?: buildCachedWeather(userPrefs.value)
        if (existingSuccess == null) {
            _weatherState.value = WeatherLoadState.Loading
        }
        val result = weatherRepository.fetchWeather(cityName, lat, lon)
        if (requestGeneration != weatherRequestGeneration) return
        result.fold(
            onSuccess = { model ->
                _weatherState.value = WeatherLoadState.Success(model)
            },
            onFailure = { err ->
                _weatherState.value = WeatherLoadState.Error(
                    message = err.localizedMessage ?: "تعذر تحديث الطقس",
                    fallback = existingSuccess
                )
            }
        )
    }

    fun selectCity(city: CityPreset) {
        viewModelScope.launch {
            userPrefsRepo.updateLocation(city.name, city.latitude, city.longitude)
            _weatherState.value = WeatherLoadState.Loading
            refreshWeather(city.name, city.latitude, city.longitude)
        }
    }

    fun searchCities(query: String) {
        val normalizedQuery = query.trim()
        citySearchJob?.cancel()
        _isSearchingCities.value = false

        if (normalizedQuery.length < MIN_CITY_QUERY_LENGTH) {
            _citySearchResults.value = emptyList()
            return
        }

        _citySearchResults.value = emptyList()
        citySearchJob = viewModelScope.launch {
            delay(CITY_SEARCH_DEBOUNCE_MILLIS)
            _isSearchingCities.value = true
            try {
                val result = weatherRepository.searchCities(normalizedQuery)
                if (!isActive) return@launch
                result.fold(
                    onSuccess = { cities -> _citySearchResults.value = cities },
                    onFailure = { _citySearchResults.value = emptyList() }
                )
            } finally {
                if (isActive) _isSearchingCities.value = false
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun detectDeviceLocation() {
        val context = getApplication<Application>()
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        fusedClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null)
            .addOnSuccessListener { location ->
                if (location != null) {
                    viewModelScope.launch {
                        val resolvedName = resolveCityName(location.latitude, location.longitude)
                        userPrefsRepo.updateLocation(
                            resolvedName,
                            location.latitude,
                            location.longitude
                        )
                        _weatherState.value = WeatherLoadState.Loading
                        refreshWeather(resolvedName, location.latitude, location.longitude)
                    }
                } else {
                    refreshCurrentWeather()
                }
            }
            .addOnFailureListener {
                refreshCurrentWeather()
            }
    }

    private suspend fun resolveCityName(lat: Double, lon: Double): String = withContext(Dispatchers.IO) {
        runCatching {
            val geocoder = Geocoder(getApplication(), Locale("ar"))
            @Suppress("DEPRECATION")
            val addresses = geocoder.getFromLocation(lat, lon, 1)
            val addr = addresses?.firstOrNull()
            addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: "موقعي الحالي"
        }.getOrDefault("موقعي الحالي")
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

    fun scheduleQuickNap(minutes: Int) {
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
                dismissMethod = DismissMethod.WORD.name,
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
        private const val MIN_CITY_QUERY_LENGTH = 2
        private const val CITY_SEARCH_DEBOUNCE_MILLIS = 300L

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: androidx.lifecycle.viewmodel.CreationExtras): T {
                val app = checkNotNull(
                    extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                ) as FajrAlarmApplication
                return AlarmViewModel(
                    application = app,
                    alarmRepository = app.container.alarmRepository,
                    weatherRepository = app.container.weatherRepository,
                    userPrefsRepo = app.container.userPreferencesRepository
                ) as T
            }
        }
    }
}
