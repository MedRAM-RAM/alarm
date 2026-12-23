package com.example

import android.app.Application
import com.example.alarm.AlarmNotifications
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmRepository
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.widget.AlarmWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(private val application: Application) {
    /** Work that must outlive the screen or service that asked for it. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }
    val alarmRepository: AlarmRepository by lazy {
        AlarmRepository(
            alarmDao = AppDatabase.getInstance(application).alarmDao(),
            scheduler = AlarmScheduler(application),
            onScheduleChanged = { AlarmWidgets.update(application) }
        )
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
    }
}
