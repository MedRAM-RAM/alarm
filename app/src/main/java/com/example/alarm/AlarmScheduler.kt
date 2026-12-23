package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.AlarmEntity
import com.example.data.local.PrayerPlace
import com.example.data.local.RepeatDays
import java.util.Calendar
import java.util.Locale

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(alarmId: Long, triggerMillis: Long) =
        set(alarmId, triggerMillis, AlarmReceiver.ACTION_TRIGGER_ALARM)

    /** A snooze has its own PendingIntent, so it never replaces the alarm's next regular ring. */
    fun scheduleSnooze(alarmId: Long, triggerMillis: Long) =
        set(alarmId, triggerMillis, AlarmReceiver.ACTION_TRIGGER_SNOOZE)

    fun cancel(alarmId: Long) = cancel(alarmId, AlarmReceiver.ACTION_TRIGGER_ALARM)

    fun cancelSnooze(alarmId: Long) = cancel(alarmId, AlarmReceiver.ACTION_TRIGGER_SNOOZE)

    private fun set(alarmId: Long, triggerMillis: Long, action: String) {
        val pendingIntent = checkNotNull(triggerIntent(alarmId, action, PendingIntent.FLAG_UPDATE_CURRENT))
        if (canScheduleExact(context)) {
            val showApp = PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(triggerMillis, showApp), pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pendingIntent)
        }
    }

    private fun cancel(alarmId: Long, action: String) {
        triggerIntent(alarmId, action, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    private fun triggerIntent(alarmId: Long, action: String, flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            Intent(context, AlarmReceiver::class.java)
                .setAction(action)
                // Not to wait behind the background broadcasts of a phone that has just woken up.
                .addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
                .putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId),
            flag or PendingIntent.FLAG_IMMUTABLE
        )

    companion object {
        fun canScheduleExact(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

        /** Without a [place], an alarm that follows Fajr rings at the hour and minute worked out when it was last stored. */
        fun computeNextTriggerMillis(
            alarm: AlarmEntity,
            nowMillis: Long = System.currentTimeMillis(),
            place: PrayerPlace? = null
        ): Long {
            val effectiveNow = maxOf(nowMillis, alarm.skippedUntilMillis)
            if (alarm.fajrOffset != null && place != null) return nextAtFajr(alarm, alarm.fajrOffset, effectiveNow, place)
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

        private fun nextAtFajr(alarm: AlarmEntity, offset: Int, nowMillis: Long, place: PrayerPlace): Long {
            // From yesterday on: far from home, the day at the place is not the day on the phone.
            val day = Calendar.getInstance().apply { timeInMillis = nowMillis; add(Calendar.DAY_OF_YEAR, -1) }
            val days = alarm.repeatDaysBitmask and RepeatDays.EVERY_DAY
            while (true) {
                if (days == 0 || RepeatDays.isDaySelected(days, day.get(Calendar.DAY_OF_WEEK))) {
                    val fajr = Fajr.millis(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH), place)
                    val ring = fajr + offset * 60_000L
                    if (ring > nowMillis) return ring
                }
                day.add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        /** The soonest ring among [alarms] and its time, pending snoozes included. */
        fun nextRing(
            alarms: List<AlarmEntity>,
            nowMillis: Long = System.currentTimeMillis()
        ): Pair<AlarmEntity, Long>? = alarms.mapNotNull { alarm ->
            listOfNotNull(
                alarm.snoozedUntilMillis.takeIf { it > nowMillis },
                if (alarm.isEnabled) computeNextTriggerMillis(alarm, nowMillis) else null
            ).minOrNull()?.let { alarm to it }
        }.minByOrNull { it.second }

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
            val hour12 = if (hour24 % 12 == 0) 12 else hour24 % 12
            return String.format(Locale.US, "%d:%02d", hour12, minute) to if (hour24 >= 12) "م" else "ص"
        }

        fun formatTime12Hour(millis: Long): Pair<String, String> {
            val time = Calendar.getInstance().apply { timeInMillis = millis }
            return formatTime12Hour(time.get(Calendar.HOUR_OF_DAY), time.get(Calendar.MINUTE))
        }

        fun formatRemainingTimeAr(triggerMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
            val totalMinutes = ((triggerMillis - nowMillis).coerceAtLeast(0L) / 60_000L).toInt()
            return "بعد " + if (totalMinutes == 0) "أقل من دقيقة" else formatDurationAr(totalMinutes)
        }

        fun formatDurationAr(totalMinutes: Int): String {
            val days = totalMinutes / (24 * 60)
            val hours = totalMinutes / 60 % 24
            val minutes = totalMinutes % 60
            // The Arabic "and" is written attached to the word after it.
            return listOfNotNull(
                if (days > 0) countedAr(days, "يوم", "يومين", "أيام", "يوماً") else null,
                if (hours > 0) countedAr(hours, "ساعة", "ساعتين", "ساعات") else null,
                if (minutes > 0 || totalMinutes == 0) countedAr(minutes, "دقيقة", "دقيقتين", "دقائق") else null
            ).joinToString(" و")
        }
    }
}

/** Arabic counted noun: دقيقة، دقيقتين، 3 دقائق، 11 دقيقة. The space never breaks, so a number keeps its noun. */
fun countedAr(n: Int, one: String, two: String, few: String, many: String = one): String = when {
    n == 1 -> one
    n == 2 -> two
    n % 100 in 3..10 -> "$n\u00A0$few"
    else -> "$n\u00A0$many"
}
