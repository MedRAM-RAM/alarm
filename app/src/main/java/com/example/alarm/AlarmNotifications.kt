package com.example.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod

object AlarmNotifications {
    const val RINGING_ID = 9001
    const val RINGING_CHANNEL = "fajr_alarm_ringing_channel"
    private const val QUIET_CHANNEL = "fajr_alarm_ringing_quiet"
    private const val MISSED_CHANNEL = "fajr_alarm_missed"
    const val WATCH_ID = 9002
    private const val WATCH_CHANNEL = "fajr_alarm_watch"

    /**
     * [onScreen] is true while the ringing screen is in front: the notification then stays quiet
     * instead of dropping a banner over the challenge.
     */
    fun ringing(context: Context, ringing: Ringing?, onScreen: Boolean): Notification {
        createChannels(context)
        val screen = Intent(context, AlarmRingingActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(context, 0, screen, flags)
        val title = ringing?.title ?: "حان وقت الاستيقاظ"
        val detail = when {
            ringing == null -> "المنبه يرن"
            ringing.canSnooze -> "غفوة " + minutesAr(ringing.alarm.snoozeMinutes)
            ringing.isTest -> ringing.alarm.getDismissMethodEnum().titleAr
            else -> "انتهت الغفوات"
        }
        return NotificationCompat.Builder(context, if (onScreen) QUIET_CHANNEL else RINGING_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_fajr)
            .setContentTitle(title)
            .setContentText(detail)
            .setPriority(if (onScreen) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(open)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .apply {
                if (!onScreen) setFullScreenIntent(open, true)
                // The foreground service posts once before it knows which alarm is ringing.
                if (ringing != null) {
                    val stop = PendingIntent.getActivity(
                        context, 1, Intent(screen).putExtra(AlarmRingingActivity.EXTRA_CHALLENGE_FOR, ringing.startedAt), flags
                    )
                    val snooze = if (ringing.canSnooze) snoozeIntent(context) else null
                    fun controls(layout: Int) = RemoteViews(context.packageName, layout).apply {
                        setTextViewText(R.id.ring_title, title)
                        setTextViewText(R.id.ring_detail, detail)
                        if (layout == R.layout.ringing_expanded) {
                            setInt(R.id.ring_title, "setMaxLines", 2)
                            setInt(R.id.ring_detail, "setMaxLines", 2)
                        }
                        setContentDescription(R.id.ring_stop, "إيقاف المنبه، " + ringing.alarm.getDismissMethodEnum().titleAr)
                        setOnClickPendingIntent(R.id.ring_stop, stop)
                        setViewVisibility(R.id.ring_snooze, if (snooze != null) View.VISIBLE else View.GONE)
                        if (snooze != null) {
                            setContentDescription(R.id.ring_snooze, detail)
                            setOnClickPendingIntent(R.id.ring_snooze, snooze)
                        }
                    }
                    setStyle(NotificationCompat.DecoratedCustomViewStyle())
                    setCustomContentView(controls(R.layout.ringing_compact))
                    setCustomHeadsUpContentView(controls(R.layout.ringing_expanded))
                    setCustomBigContentView(controls(R.layout.ringing_expanded))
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

    /**
     * Watches leave ongoing notifications on the phone, and the one of the ringing is ongoing. This one reaches
     * them, whatever their make, through the app that pairs them. [times] counts the buzzes.
     */
    fun buzzWatch(context: Context, ringing: Ringing, times: Int) = sendToWatch(
        context,
        ringing.alarm.label.ifBlank { "حان وقت الاستيقاظ" },
        AlarmScheduler.formatTime12Hour(System.currentTimeMillis()).let { (time, period) -> "$time $period" } +
            // Some watches keep still for a text they have just shown.
            if (times > 1) " · التنبيه $times" else ""
    ) {
        if (ringing.canSnooze) {
            addAction(R.drawable.ic_alarm, "غفوة ${minutesAr(ringing.alarm.snoozeMinutes)}", snoozeIntent(context))
        }
        // The other challenges are there to be solved on the phone.
        if (ringing.alarm.getDismissMethodEnum() == DismissMethod.SLIDE) {
            addAction(R.drawable.ic_stat_fajr, "إيقاف", serviceIntent(context, AlarmRingingService.ACTION_DISMISS_ALARM))
        }
    }

    /** Shows at once whether the watch gets anything from this app. */
    fun tryWatch(context: Context) = sendToWatch(
        context, "تجربة تنبيه الساعة",
        "إن لم يصل إلى ساعتك، فاسمح في تطبيقها بإشعارات «${context.getString(R.string.app_name)}»، حتى وشاشة الهاتف مضاءة"
    )

    fun calmWatch(context: Context) = manager(context).cancel(WATCH_ID)

    private fun sendToWatch(context: Context, title: String, text: String, actions: NotificationCompat.Builder.() -> Unit = {}) {
        createChannels(context)
        val notification = NotificationCompat.Builder(context, WATCH_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_fajr)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setTimeoutAfter(60_000L)
            .apply(actions)
            .build()
        manager(context).notify(WATCH_ID, notification)
    }

    private fun snoozeIntent(context: Context) = serviceIntent(context, AlarmRingingService.ACTION_SNOOZE_ALARM)

    private fun serviceIntent(context: Context, action: String) = PendingIntent.getService(
        context,
        0,
        Intent(context, AlarmRingingService::class.java).setAction(action),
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
                channel(MISSED_CHANNEL, "منبهات فاتتك", NotificationManager.IMPORTANCE_DEFAULT),
                channel(WATCH_CHANNEL, "تنبيه الساعة الذكية", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    // A watch only buzzes for what the phone buzzes for; a millisecond is enough, and nobody feels it.
                    vibrationPattern = longArrayOf(0, 1)
                    enableVibration(true)
                }
            )
        )
    }

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}

fun minutesAr(minutes: Int): String = countedAr(minutes, "دقيقة", "دقيقتين", "دقائق")
