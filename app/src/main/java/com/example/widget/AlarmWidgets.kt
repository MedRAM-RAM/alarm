package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.os.SystemClock
import android.os.UserManager
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import com.example.FajrAlarmApplication
import com.example.MainActivity
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.ui.AppRequest
import com.example.ui.components.Dates
import com.example.ui.components.clearOf
import com.example.ui.components.dayTurn
import com.example.ui.components.hourOfDay
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The dial of the day with the next alarm, as on the first page of the app. */
class DialWidget : AlarmWidget()

/** The time and the date beside the next alarm. */
class ClockWidget : AlarmWidget()

/** Starts a nap with one tap and then counts it down. */
class NapWidget : AlarmWidget() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_NAP) return super.onReceive(context, intent)
        val app = context.applicationContext as FajrAlarmApplication
        val minutes = intent.getIntExtra(EXTRA_MINUTES, 0)
        val result = goAsync()
        app.container.scope.launch {
            val repository = app.container.alarmRepository
            if (minutes > 0) repository.startNap(minutes) else repository.getAllAlarmsOnce().filter { it.deleteAfterUse }.forEach { repository.deleteAlarm(it.id) }
            AlarmWidgets.update(app).join()
        }.invokeOnCompletion { result?.finish() }
    }

    companion object {
        const val ACTION_NAP = "com.example.widget.NAP"

        /** Zero ends the running nap. */
        const val EXTRA_MINUTES = "minutes"
    }
}

abstract class AlarmWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = draw(context)

    private fun draw(context: Context) {
        val result = goAsync()
        AlarmWidgets.update(context).invokeOnCompletion { result?.finish() }
    }
}

/** All widgets show the same thing, the stored alarms, so they are drawn together. */
object AlarmWidgets {
    private var pending: Job? = null

    /** Called on every stored change; a burst of them draws once. */
    @Synchronized
    fun update(context: Context): Job {
        val app = context.applicationContext as FajrAlarmApplication
        pending?.cancel()
        return app.container.scope.launch {
            delay(100)
            draw(app)
        }.also { pending = it }
    }

    private suspend fun draw(app: FajrAlarmApplication) {
        // Before the first unlock after a reboot there are no widgets, and asking for them is an error.
        if (!app.getSystemService(UserManager::class.java).isUserUnlocked) return
        val manager = AppWidgetManager.getInstance(app) ?: return
        fun ids(provider: Class<out AlarmWidget>) = manager.getAppWidgetIds(ComponentName(app, provider))
        val dials = ids(DialWidget::class.java)
        val clocks = ids(ClockWidget::class.java)
        val naps = ids(NapWidget::class.java)
        if (dials.isEmpty() && clocks.isEmpty() && naps.isEmpty()) return

        val alarms = app.container.alarmRepository.getAllAlarmsOnce()
        val now = System.currentTimeMillis()
        dials.forEach { manager.updateAppWidget(it, dial(app, alarms, now, manager.getAppWidgetOptions(it))) }
        clocks.forEach { manager.updateAppWidget(it, clock(app, alarms, now, manager.getAppWidgetOptions(it))) }
        if (naps.isNotEmpty()) manager.updateAppWidget(naps, nap(app, alarms, now))
    }

    private fun dial(context: Context, alarms: List<AlarmEntity>, now: Long, options: Bundle): RemoteViews {
        val next = AlarmScheduler.nextRing(alarms, now)?.second
        val side = minOf(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH), options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT))
            .coerceIn(110, 240) * context.resources.displayMetrics.density
        return RemoteViews(context.packageName, R.layout.widget_dial).apply {
            setImageViewBitmap(R.id.dial, drawDial(context, side.roundToInt(), now, next))
            setContentDescription(R.id.dial, if (next == null) "لا منبه مفعّل" else "المنبه القادم ${Dates.weekday(next)} ${time(next)}")
            setOnClickPendingIntent(android.R.id.background, open(context, if (next == null) AppRequest.NEW_ALARM else null))
        }
    }

    /** The app's own ring and digits. Drawn, since a widget cannot load the app's fonts. */
    internal fun drawDial(context: Context, side: Int, now: Long, next: Long?): Bitmap {
        val bitmap = createBitmap(side, side)
        val canvas = Canvas(bitmap)
        val unit = side / 160f
        val ink = ContextCompat.getColor(context, R.color.widget_ink)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.BUTT }
        fun tick(turn: Float, outer: Float, inner: Float, width: Float) {
            val angle = (turn - .25f) * 2 * PI.toFloat()
            paint.strokeWidth = width * unit
            canvas.drawLine(
                side / 2f + cos(angle) * outer * unit, side / 2f + sin(angle) * outer * unit,
                side / 2f + cos(angle) * inner * unit, side / 2f + sin(angle) * inner * unit, paint
            )
        }
        val start = dayTurn(hourOfDay(now))
        val span = if (next == null) 0f else ((next - now) / DAY).coerceAtMost(1f)
        paint.color = ink
        repeat(TICKS) { i ->
            val behind = (i / TICKS.toFloat() - start).mod(1f)
            val clear = if (next == null) 1f else clearOf(behind - span, TICKS)
            paint.alpha = ((if (behind <= span) 255 else 48) * clear).roundToInt()
            tick(i / TICKS.toFloat(), 70f, 61f, 2f)
        }
        paint.alpha = 255
        paint.textAlign = Paint.Align.CENTER
        if (next == null) {
            paint.typeface = ResourcesCompat.getFont(context, R.font.fajr_medium)
            paint.textSize = 16f * unit
            canvas.drawText("لا منبه", side / 2f, side / 2f + 6f * unit, paint)
            return bitmap
        }
        paint.typeface = ResourcesCompat.getFont(context, R.font.clock_semibold)
        paint.textSize = 35f * unit
        paint.letterSpacing = -.03f
        canvas.drawText(AlarmScheduler.formatTime12Hour(next).first, side / 2f, side / 2f + 8f * unit, paint)
        paint.typeface = ResourcesCompat.getFont(context, R.font.fajr_medium)
        paint.textSize = 13f * unit
        paint.letterSpacing = 0f
        paint.color = ContextCompat.getColor(context, R.color.widget_muted)
        canvas.drawText((if (hourOfDay(next) < 12f) "صباح " else "مساء ") + Dates.weekday(next), side / 2f, side / 2f + 28f * unit, paint)
        paint.color = ContextCompat.getColor(context, R.color.accent)
        paint.strokeCap = Paint.Cap.ROUND
        tick(start + span, 71f, 54f, 4f)
        return bitmap
    }

    private fun clock(context: Context, alarms: List<AlarmEntity>, now: Long, options: Bundle): RemoteViews {
        val next = AlarmScheduler.nextRing(alarms, now)?.second
        // The size on an upright phone; zero from launchers that do not tell.
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        val tall = height >= 170
        return RemoteViews(context.packageName, if (tall) R.layout.widget_clock_tall else R.layout.widget_clock).apply {
            // A low row has no room for a second line, a narrow one none for the button beside the date.
            setViewVisibility(R.id.date, if (height in 1..75) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.add, if (!tall && width in 1..319) View.GONE else View.VISIBLE)
            setTextViewText(R.id.alarm_time, if (next == null) "لا منبه" else time(next))
            setTextViewText(R.id.alarm_day, if (next == null) "" else Dates.weekday(next))
            setViewVisibility(R.id.alarm_day, if (next == null) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(android.R.id.background, open(context, null))
            setOnClickPendingIntent(R.id.add, open(context, AppRequest.NEW_ALARM))
        }
    }

    private fun nap(context: Context, alarms: List<AlarmEntity>, now: Long): RemoteViews {
        val running = alarms.firstOrNull { it.deleteAfterUse && it.isEnabled }
        return RemoteViews(context.packageName, R.layout.widget_nap).apply {
            setViewVisibility(R.id.idle, if (running == null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.running, if (running == null) View.GONE else View.VISIBLE)
            setOnClickPendingIntent(android.R.id.background, open(context, AppRequest.SLEEP))
            listOf(R.id.nap_short to 15, R.id.nap_middle to 25, R.id.nap_long to 45).forEach { (id, minutes) ->
                // In the digits of the phone, like the countdown that takes their place.
                setTextViewText(id, "%d د".format(minutes))
                setOnClickPendingIntent(id, napIntent(context, minutes))
            }
            if (running != null) {
                val at = running.snoozedUntilMillis.takeIf { it > now } ?: running.nextTriggerMillis
                setChronometerCountDown(R.id.left, true)
                setChronometer(R.id.left, SystemClock.elapsedRealtime() + (at - now), null, true)
                setTextViewText(R.id.until, "تصحو ${time(at)}")
                setOnClickPendingIntent(R.id.cancel, napIntent(context, 0))
            }
        }
    }

    /** Written by the same formatter as the widget's clock, so both use the digits of the phone. */
    private fun time(millis: Long) = "${DateFormat.format("h:mm", millis)} ${AlarmScheduler.formatTime12Hour(millis).second}"

    private fun open(context: Context, request: AppRequest?): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).setAction(if (request == null) Intent.ACTION_MAIN else "com.example.${request.name}"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun napIntent(context: Context, minutes: Int): PendingIntent = PendingIntent.getBroadcast(
        context, minutes,
        Intent(context, NapWidget::class.java).setAction(NapWidget.ACTION_NAP).putExtra(NapWidget.EXTRA_MINUTES, minutes),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Twenty minutes each: ten, as in the app, would run together at this size. */
    private const val TICKS = 72
    private const val DAY = 86_400_000f
}
