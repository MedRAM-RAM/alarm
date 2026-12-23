package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val isSnooze = intent.action == ACTION_TRIGGER_SNOOZE
        if (!isSnooze && intent.action != ACTION_TRIGGER_ALARM) return
        val alarmId = intent.getLongExtra(EXTRA_ALARM_ID, -1L)
        if (alarmId <= 0L) return

        // AlarmManager's wake lock ends with this method; hold one until the service has its own.
        context.getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "FajrAlarm::Handover")
            .acquire(15_000L)
        ContextCompat.startForegroundService(
            context,
            Intent(context, AlarmRingingService::class.java)
                .setAction(AlarmRingingService.ACTION_START_ALARM)
                .putExtra(EXTRA_ALARM_ID, alarmId)
                .putExtra(EXTRA_IS_SNOOZE, isSnooze)
        )
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.example.alarm.ACTION_TRIGGER_ALARM"
        const val ACTION_TRIGGER_SNOOZE = "com.example.alarm.ACTION_TRIGGER_SNOOZE"
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
    }
}
