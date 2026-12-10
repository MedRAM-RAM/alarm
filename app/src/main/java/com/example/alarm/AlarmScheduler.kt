package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.AlarmEntity
import com.example.data.local.RepeatDays
import java.util.Calendar
import java.util.Locale

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleAlarm(alarm: AlarmEntity) {
        if (!alarm.isEnabled) {
            cancelAlarm(alarm.id)
            return
        }
        val triggerMillis = computeNextTriggerMillis(alarm)
        scheduleExactAt(alarm.id, triggerMillis)
    }

    fun scheduleSnooze(alarmId: Long, snoozeMinutes: Int) {
        val triggerMillis = computeSnoozeTargetMillis(snoozeMinutes = snoozeMinutes)
        scheduleExactAt(alarmId, triggerMillis, isSnooze = true)
    }

    private fun scheduleExactAt(alarmId: Long, triggerMillis: Long, isSnooze: Boolean = false) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_IS_SNOOZE, isSnooze)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val showAppIntent = Intent(context, MainActivity::class.java)
        val showPendingIntent = PendingIntent.getActivity(
            context,
            alarmId.toInt() + 100_000,
            showAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            val clockInfo = AlarmManager.AlarmClockInfo(triggerMillis, showPendingIntent)
            alarmManager.setAlarmClock(clockInfo, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerMillis,
                pendingIntent
            )
        }
    }

    fun cancelAlarm(alarmId: Long) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_ALARM
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    companion object {
        fun computeNextTriggerMillis(
            alarm: AlarmEntity,
            nowMillis: Long = System.currentTimeMillis()
        ): Long {
            val effectiveNow = maxOf(nowMillis, alarm.skippedUntilMillis)
            val now = Calendar.getInstance().apply { timeInMillis = effectiveNow }
            val candidate = Calendar.getInstance().apply {
                timeInMillis = effectiveNow
                set(Calendar.HOUR_OF_DAY, alarm.hour)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (alarm.repeatDaysBitmask == 0) {
                if (candidate.timeInMillis <= now.timeInMillis) {
                    candidate.add(Calendar.DAY_OF_YEAR, 1)
                }
                return candidate.timeInMillis
            }

            for (offset in 0..7) {
                val test = (candidate.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, offset)
                }
                val dayOfWeek = test.get(Calendar.DAY_OF_WEEK)
                if (RepeatDays.isDaySelected(alarm.repeatDaysBitmask, dayOfWeek) &&
                    test.timeInMillis > now.timeInMillis
                ) {
                    return test.timeInMillis
                }
            }

            candidate.add(Calendar.DAY_OF_YEAR, 1)
            return candidate.timeInMillis
        }

        fun computeSnoozeTargetMillis(
            nowMillis: Long = System.currentTimeMillis(),
            snoozeMinutes: Int
        ): Long = nowMillis + snoozeMinutes.coerceAtLeast(1) * 60_000L

        fun computeQuickNapTargetMillis(
            nowMillis: Long = System.currentTimeMillis(),
            minutes: Int
        ): Long {
            val target = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                val hasPartialMinute = get(Calendar.SECOND) > 0 || get(Calendar.MILLISECOND) > 0
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (hasPartialMinute) add(Calendar.MINUTE, 1)
                add(Calendar.MINUTE, minutes.coerceAtLeast(1))
            }
            return target.timeInMillis
        }

        fun formatTime12Hour(hour24: Int, minute: Int): Pair<String, String> {
            val isPm = hour24 >= 12
            val hour12 = when {
                hour24 == 0 -> 12
                hour24 > 12 -> hour24 - 12
                else -> hour24
            }
            val timePart = String.format(Locale.US, "%02d:%02d", hour12, minute)
            val periodPart = if (isPm) "م" else "ص"
            return timePart to periodPart
        }

        fun formatRemainingTimeAr(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            val diff = (triggerMillis - nowMillis).coerceAtLeast(0L)
            val totalMinutes = (diff / 60_000L).toInt()
            val days = totalMinutes / (24 * 60)
            val hours = (totalMinutes % (24 * 60)) / 60
            val minutes = totalMinutes % 60

            return buildString {
                append("بعد ")
                if (days > 0) {
                    append(if (days == 1) "يوم واحد" else "$days أيام")
                    if (hours > 0) append(" و ")
                }
                if (hours > 0) {
                    append(
                        when (hours) {
                            1 -> "ساعة"
                            2 -> "ساعتين"
                            in 3..10 -> "$hours ساعات"
                            else -> "$hours ساعة"
                        }
                    )
                    if (minutes > 0) append(" و ")
                }
                if (minutes > 0 || (days == 0 && hours == 0)) {
                    append(
                        when (minutes) {
                            0 -> "أقل من دقيقة"
                            1 -> "دقيقة"
                            2 -> "دقيقتين"
                            in 3..10 -> "$minutes دقائق"
                            else -> "$minutes دقيقة"
                        }
                    )
                }
            }
        }
    }
}
