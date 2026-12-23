package com.example

import android.app.Application
import android.content.res.Configuration
import android.os.UserManager
import com.example.alarm.AlarmNotifications
import com.example.alarm.AlarmScheduler
import com.example.alarm.PhoneStarter
import com.example.data.local.AlarmRepository
import com.example.data.local.AppDatabase
import com.example.data.local.PrayerPlaceStore
import com.example.data.local.UserPreferencesRepository
import com.example.widget.AlarmWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retry
import kotlinx.coroutines.launch

class AppContainer(private val application: Application) {
    /** Work that must outlive the screen or service that asked for it. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }
    val prayerPlaces: PrayerPlaceStore by lazy { PrayerPlaceStore(application) }
    val alarmRepository: AlarmRepository by lazy {
        AlarmRepository(
            alarmDao = AppDatabase.getInstance(application).alarmDao(),
            scheduler = AlarmScheduler(application),
            places = prayerPlaces,
            onScheduleChanged = { AlarmWidgets.update(application) }
        )
    }

    val phoneStarter: PhoneStarter by lazy { PhoneStarter(application) }

    /** Keeps the phone's own starter, on the few that have one, at the next ring. */
    fun followNextRing() {
        if (!phoneStarter.isAvailable) return
        scope.launch {
            flow { emitAll(alarmRepository.allAlarms) }
                // They cannot be read while the phone is locked and they still sit in storage it cannot open.
                .retry { delay(60_000); true }
                .combine(phoneStarter.isOn) { alarms, on -> if (on) AlarmScheduler.nextRing(alarms)?.second else null }
                .distinctUntilChanged()
                .collect(phoneStarter::startFor)
        }
    }

    /** The widgets wear the look and the clock face of the app. */
    fun dressWidgets() {
        scope.launch {
            // Read before the first unlock, the settings would seem to be empty and stay so.
            while (!application.getSystemService(UserManager::class.java).isUserUnlocked) delay(60_000)
            userPreferencesRepository.userPrefs
                .map { listOf(it.look, it.clockFace, it.widgetLook, it.widgetTheme, it.widgetGround) }
                .distinctUntilChanged()
                .drop(1)
                .collect { AlarmWidgets.update(application) }
        }
    }

    fun rescheduleAlarms(): Job = scope.launch {
        // Fails only while the phone is locked and the alarms still sit in storage it cannot open.
        runCatching { alarmRepository.rescheduleAll() }.getOrNull()?.forEach {
            AlarmNotifications.showMissed(application, it, rang = false)
        }
        AlarmWidgets.update(application)
    }
}

class FajrAlarmApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.followNextRing()
        container.dressWidgets()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        AlarmWidgets.update(this)
    }
}
