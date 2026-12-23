package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlarmEntity

object AlarmNotifications {
    const val RINGING_ID = 9001
    const val RINGING_CHANNEL = "fajr_alarm_ringing_channel"
    private const val QUIET_CHANNEL = "fajr_alarm_ringing_quiet"
    private const val MISSED_CHANNEL = "fajr_alarm_missed"

    /**
     * [onScreen] is true while the ringing screen is in front: the notification then stays quiet
     * instead of dropping a banner over the challenge.
     */
    fun ringing(context: Context, ringing: Ringing?, onScreen: Boolean): Notification {
        createChannels(context)
        val openChallenge = PendingIntent.getActivity(
            context,
            0,
            Intent(context, AlarmRingingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, if (onScreen) QUIET_CHANNEL else RINGING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_fajr)
            .setContentTitle(ringing?.alarm?.label?.ifBlank { null } ?: "حان وقت الاستيقاظ")
            .setContentText("افتح لحل التحدي وإيقاف الرنين")
            .setPriority(if (onScreen) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(openChallenge)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .apply {
                if (!onScreen) setFullScreenIntent(openChallenge, true)
                if (ringing?.canSnooze == true) {
                    addAction(0, "غفوة ${minutesAr(ringing.alarm.snoozeMinutes)}", snoozeIntent(context))
                }
            }
            .build()
    }

    /** [rang] is false when the phone was off at the time. */
    fun showMissed(context: Context, alarm: AlarmEntity, rang: Boolean) {
        createChannels(context)
        val (time, period) = AlarmScheduler.formatTime12Hour(alarm.hour, alarm.minute)
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, MISSED_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_fajr)
            .setContentTitle("فاتك منبّه الساعة $time $period")
            .setContentText(
                listOfNotNull(
                    alarm.label.ifBlank { null },
                    if (rang) "رنّ دون أن يوقفه أحد" else "كان الهاتف مغلقاً في موعده"
                ).joinToString("، ")
            )
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        manager(context).notify("missed", alarm.id.toInt(), notification)
    }

    private fun snoozeIntent(context: Context) = PendingIntent.getService(
        context,
        0,
        Intent(context, AlarmRingingService::class.java).setAction(AlarmRingingService.ACTION_SNOOZE_ALARM),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        fun channel(id: String, name: String, importance: Int) = NotificationChannel(id, name, importance).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        manager(context).createNotificationChannels(
            listOf(
                channel(RINGING_CHANNEL, "رنين المنبه", NotificationManager.IMPORTANCE_HIGH).apply { setBypassDnd(true) },
                channel(QUIET_CHANNEL, "الرنين أثناء حل التحدي", NotificationManager.IMPORTANCE_LOW),
                channel(MISSED_CHANNEL, "منبهات فاتتك", NotificationManager.IMPORTANCE_DEFAULT)
            )
        )
    }

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}

fun minutesAr(minutes: Int): String = countedAr(minutes, "دقيقة", "دقيقتين", "دقائق")
