package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.FajrAlarmApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                val pendingResult = goAsync()
                val app = context.applicationContext as? FajrAlarmApplication
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                    try {
                        app?.container?.alarmRepository?.rescheduleAllEnabled()
                    } catch (_: Exception) {
                        // Keep the broadcast receiver from crashing if storage is temporarily unavailable.
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}
