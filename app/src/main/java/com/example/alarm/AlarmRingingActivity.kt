package com.example.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.FajrAlarmApplication
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.PatternMode
import com.example.data.local.WordDifficulty
import com.example.ui.screens.AlarmRingingScreen
import com.example.ui.theme.FajrAlarmTheme
import kotlinx.coroutines.launch

class AlarmRingingActivity : ComponentActivity() {

    private var startMillis: Long = System.currentTimeMillis()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        turnScreenOnAndUnlock()
        startMillis = System.currentTimeMillis()

        val app = application as FajrAlarmApplication
        val alarmId = intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L)
        val isTest = intent.getBooleanExtra(AlarmRingingService.EXTRA_IS_TEST, false)
        val snoozeCount = intent.getIntExtra(AlarmRingingService.EXTRA_SNOOZE_COUNT, 0)

        setContent {
            val prefs by app.container.userPreferencesRepository.userPrefs
                .collectAsStateWithLifecycle(initialValue = com.example.data.local.UserPrefsState())

            var loadedAlarm by remember { mutableStateOf<AlarmEntity?>(null) }
            var ready by remember { mutableStateOf(false) }

            androidx.compose.runtime.LaunchedEffect(alarmId) {
                loadedAlarm = if (alarmId > 0) {
                    app.container.alarmRepository.getAlarmById(alarmId)
                } else {
                    null
                }
                ready = true
            }

            // Prevent dismissing alarm with system back button
            BackHandler(enabled = true) {}

            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl
            ) {
                FajrAlarmTheme(darkTheme = prefs.isDarkTheme) {
                if (ready) {
                    val activeAlarm = loadedAlarm ?: AlarmEntity(
                        id = 0,
                        hour = 6,
                        minute = 30,
                        label = "تجربة المنبه",
                        dismissMethod = DismissMethod.WORD.name,
                        wordDifficulty = WordDifficulty.MEDIUM.name,
                        patternMode = PatternMode.RANDOM_TRACE.name
                    )

                    AlarmRingingScreen(
                        alarm = activeAlarm,
                        wordLanguage = prefs.wordLanguage,
                        cachedTempC = prefs.cachedTempC,
                        cachedCondition = prefs.cachedWeatherCode?.let {
                            com.example.data.weather.WmoWeatherMapper.toArabicCondition(it)
                        },
                        cityName = prefs.cityName,
                        isTestMode = isTest,
                        snoozeCount = snoozeCount,
                        onDismissCompleted = {
                            val durationSec = ((System.currentTimeMillis() - startMillis) / 1000L).toInt()
                                .coerceAtLeast(1)
                            lifecycleScope.launch {
                                if (!isTest) {
                                    app.container.alarmRepository.recordWakeHistory(
                                        alarmLabel = activeAlarm.label,
                                        dismissMethod = activeAlarm.dismissMethod,
                                        snoozeCount = snoozeCount,
                                        challengeDurationSeconds = durationSec
                                    )
                                }
                                if (!isTest && activeAlarm.id > 0) {
                                    if (activeAlarm.repeatDaysBitmask == 0) {
                                        app.container.alarmRepository.toggleAlarm(activeAlarm, false)
                                    } else {
                                        app.container.alarmRepository.clearSkipNext(activeAlarm)
                                    }
                                }
                                stopRingingService()
                                finish()
                            }
                        },
                        onSnooze = {
                            if (isTest || activeAlarm.id <= 0) {
                                stopRingingService()
                                finish()
                            } else {
                                val snoozeIntent = Intent(this, AlarmRingingService::class.java).apply {
                                    action = AlarmRingingService.ACTION_SNOOZE_ALARM
                                    putExtra(AlarmReceiver.EXTRA_ALARM_ID, activeAlarm.id)
                                    putExtra(
                                        AlarmRingingService.EXTRA_SNOOZE_MINUTES,
                                        activeAlarm.snoozeMinutes
                                    )
                                }
                                startService(snoozeIntent)
                                finish()
                            }
                        }
                    )
                }
            }
            }
        }
    }

    private fun stopRingingService() {
        val stopIntent = Intent(this, AlarmRingingService::class.java).apply {
            action = AlarmRingingService.ACTION_STOP_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, intent.getLongExtra(AlarmReceiver.EXTRA_ALARM_ID, -1L))
            putExtra(AlarmRingingService.EXTRA_IS_TEST, intent.getBooleanExtra(AlarmRingingService.EXTRA_IS_TEST, false))
        }
        startService(stopIntent)
    }

    private fun turnScreenOnAndUnlock() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
