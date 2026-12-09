package com.example

import android.app.Application
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmRepository
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.weather.WeatherRepository

class AppContainer(application: Application) {
    private val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(application)
    }
    val alarmScheduler: AlarmScheduler by lazy { AlarmScheduler(application) }
    val alarmRepository: AlarmRepository by lazy {
        AlarmRepository(database.alarmDao(), alarmScheduler)
    }
    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(userPreferencesRepository)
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
