package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.UserManager
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import com.example.FajrAlarmApplication
import com.example.MainActivity
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.ClockFace
import com.example.data.local.PrayerPlace
import com.example.data.local.ThemeMode
import com.example.data.local.UserPrefsState
import com.example.data.local.WidgetGround
import com.example.ui.AppRequest
import com.example.ui.components.Dates
import com.example.ui.components.nextFajr
import com.example.ui.components.offsetText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The dial of the day with the next alarm, as on the first page of the app. */
class DialWidget : AlarmWidget()

/** The time and the date beside the next alarm. */
class ClockWidget : AlarmWidget()

/** The next Fajr at the chosen place and the time left until it. */
class FajrWidget : AlarmWidget()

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

/** The widgets in the order the app offers them. [width] and [height] are the usual size, in dp. */
enum class WidgetKind(val titleAr: String, val provider: Class<out AlarmWidget>, val width: Int, val height: Int) {
    DIAL("القرص", DialWidget::class.java, 156, 156),
    CLOCK("الساعة", ClockWidget::class.java, 312, 84),
    FAJR("الفجر", FajrWidget::class.java, 312, 172),
    NAP("القيلولة", NapWidget::class.java, 312, 76)
}

/** All widgets show the same thing, the stored alarms, so they are drawn together. */
object AlarmWidgets {
    private var pending: Job? = null
    private val placed = MutableStateFlow(emptySet<WidgetKind>())

    /** Those that are on the home screen, as of the last [update]. */
    val onScreen: StateFlow<Set<WidgetKind>> = placed.asStateFlow()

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
        val ids = WidgetKind.entries.associateWith { manager.getAppWidgetIds(ComponentName(app, it.provider)) }.filterValues { it.isNotEmpty() }
        placed.value = ids.keys
        if (ids.isEmpty()) return

        val content = with(app.container) {
            WidgetContent(app, alarmRepository.getAllAlarmsOnce(), prayerPlaces.place.value, userPreferencesRepository.userPrefs.first())
        }
        ids.forEach { (kind, all) -> all.forEach { manager.updateAppWidget(it, content.views(kind, manager.getAppWidgetOptions(it))) } }
        ids[WidgetKind.FAJR]?.let { content.redrawAfterFajr(it) }
    }
}

/** What there is to show at one moment, and the colours to show it in. */
class WidgetContent(
    private val context: Context,
    private val alarms: List<AlarmEntity>,
    private val place: PrayerPlace?,
    private val prefs: UserPrefsState,
    private val now: Long = System.currentTimeMillis()
) {
    private val density = context.resources.displayMetrics.density
    private val next = AlarmScheduler.nextRing(alarms, now)?.second

    // From Android 12 on a widget carries the colours for both modes and changes by itself; before, it is drawn again.
    private val both = prefs.widgetTheme == ThemeMode.SYSTEM && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    private val night = colors(
        both || prefs.widgetTheme == ThemeMode.DARK || prefs.widgetTheme == ThemeMode.SYSTEM &&
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    )
    private val day = if (both) colors(false) else night

    private fun colors(dark: Boolean) = WidgetColors(prefs.widgetLook ?: prefs.look, dark, now, prefs.widgetGround == WidgetGround.CLEAR)

    fun views(kind: WidgetKind, options: Bundle): RemoteViews {
        // The size on an upright phone; zero from launchers that do not tell.
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: kind.width
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: kind.height
        return when (kind) {
            WidgetKind.DIAL -> dial(minOf(maxOf(width, options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)), height).coerceIn(110, 240))
            WidgetKind.CLOCK -> clock(width, height)
            WidgetKind.FAJR -> fajr(width, height)
            WidgetKind.NAP -> nap()
        }.apply { ground(width, height) }
    }

    private fun RemoteViews.color(id: Int, method: String, pick: (WidgetColors) -> Int) {
        if (both && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setColorInt(id, method, pick(day), pick(night)) else setInt(id, method, pick(night))
    }

    private fun RemoteViews.text(pick: (WidgetColors) -> Int, vararg ids: Int) = ids.forEach { color(it, "setTextColor", pick) }

    private fun RemoteViews.tint(id: Int, pick: (WidgetColors) -> Int, alpha: Float = 1f) {
        color(id, "setColorFilter", pick)
        setInt(id, "setImageAlpha", (alpha * 255).toInt())
    }

    private fun RemoteViews.picture(id: Int, method: String = "setImageIcon", draw: (WidgetColors) -> Bitmap) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return setImageViewBitmap(id, draw(night))
        val dark = Icon.createWithBitmap(draw(night))
        if (both) setIcon(id, method, Icon.createWithBitmap(draw(day)), dark) else setIcon(id, method, dark)
    }

    private fun RemoteViews.ground(width: Int, height: Int) {
        val alpha = prefs.widgetGround.alpha
        if (alpha == 0f) return setViewVisibility(R.id.ground, View.GONE)
        if (night.lights.isEmpty()) return tint(R.id.ground, { it.ground }, alpha)
        setInt(R.id.ground, "setImageAlpha", (alpha * 255).toInt())
        // Older phones cannot cut a picture along the corners of the widget, so they get it cut, and in full size.
        val cut = Build.VERSION.SDK_INT < Build.VERSION_CODES.S
        val scale = if (cut) density else .5f
        picture(R.id.ground) { WidgetArt.ground((width * scale).roundToInt(), (height * scale).roundToInt(), if (cut) 22 * density else 0f, it) }
    }

    private fun RemoteViews.plate(id: Int) = tint(id, { it.ink }, .13f)

    private fun dial(size: Int): RemoteViews {
        val side = (size * density).roundToInt()
        val face = prefs.clockFace
        // shortcut: a clock with hands needs Android 12 to wear the app's own, so before that the dial keeps its ticks.
        val hands = face == ClockFace.HANDS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        return RemoteViews(context.packageName, if (hands) R.layout.widget_hands else R.layout.widget_dial).apply {
            if (hands) {
                picture(R.id.dial, "setDial") { WidgetArt.clockPlate(context, side, next, it) }
                picture(R.id.dial, "setHourHand") { WidgetArt.hourHand(side, it) }
                picture(R.id.dial, "setMinuteHand") { WidgetArt.minuteHand(side, next, it) }
            } else {
                picture(R.id.dial) { WidgetArt.dial(context, side, now, next, face, it) }
                setContentDescription(R.id.dial, if (next == null) "لا منبه مفعّل" else "المنبه القادم ${Dates.weekday(next)} ${time(next)}")
            }
            setOnClickPendingIntent(android.R.id.background, open(if (next == null) AppRequest.NEW_ALARM else null))
        }
    }

    private fun clock(width: Int, height: Int): RemoteViews {
        val tall = height >= TALL
        return RemoteViews(context.packageName, if (tall) R.layout.widget_clock_tall else R.layout.widget_clock).apply {
            // A low row has no room for a second line, a narrow one none for the button beside the date.
            setViewVisibility(R.id.date, if (height <= 75) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.add, if (!tall && width < 320) View.GONE else View.VISIBLE)
            setTextViewText(R.id.alarm_time, if (next == null) "لا منبه" else time(next))
            setTextViewText(R.id.alarm_day, if (next == null) "" else Dates.weekday(next))
            // In two rows it also keeps the button at the end.
            setViewVisibility(R.id.alarm_day, if (next == null && !tall) View.GONE else View.VISIBLE)
            text({ it.ink }, R.id.clock, R.id.alarm_time)
            text({ it.muted }, R.id.date, R.id.alarm_day)
            tint(R.id.alarm_icon, { it.muted })
            tint(R.id.add_plate, { it.ink })
            tint(R.id.add_icon, { it.onPlate })
            setOnClickPendingIntent(android.R.id.background, open(null))
            setOnClickPendingIntent(R.id.add, open(AppRequest.NEW_ALARM))
        }
    }

    private fun fajr(width: Int, height: Int): RemoteViews {
        val tall = height >= TALL
        return RemoteViews(context.packageName, if (tall) R.layout.widget_fajr_tall else R.layout.widget_fajr).apply {
            text({ it.ink }, R.id.fajr_time, R.id.left)
            text({ it.muted }, R.id.fajr_period, R.id.fajr_place, R.id.left_name)
            setOnClickPendingIntent(android.R.id.background, open(if (place == null) AppRequest.PLACE else null))
            setViewVisibility(R.id.until_fajr, if (place == null || width < 240) View.GONE else View.VISIBLE)
            if (tall) {
                text({ it.muted }, R.id.fajr_alarm)
                tint(R.id.alarm_icon, { it.muted })
            }
            if (place == null) {
                setTextViewText(R.id.fajr_time, "–:––")
                setTextViewText(R.id.fajr_period, "")
                setTextViewText(R.id.fajr_place, "حدد مكان الصلاة ليظهر الفجر")
                if (tall) setTextViewText(R.id.fajr_alarm, "ثم أضف منبهاً يرن معه")
                return@apply
            }
            val at = nextFajr(place, now)
            setTextViewText(R.id.fajr_time, digits(at))
            setTextViewText(R.id.fajr_period, AlarmScheduler.formatTime12Hour(at).second)
            setTextViewText(R.id.fajr_place, "فجر ${Dates.weekday(at)} · ${place.name}")
            setChronometerCountDown(R.id.left, true)
            setChronometer(R.id.left, SystemClock.elapsedRealtime() + (at - now), null, true)
            if (!tall) return@apply
            val before = nextFajr(place, at - 26 * 3_600_000)
            picture(R.id.passed) {
                WidgetArt.line(((width - 40) * density).roundToInt(), (14 * density).roundToInt(), 2 * density, (now - before) / (at - before).toFloat(), it)
            }
            val alarm = AlarmScheduler.nextRing(alarms.filter { it.fajrOffset != null }, now)
            setTextViewText(R.id.fajr_alarm, if (alarm == null) "لا منبه مع الفجر" else "${time(alarm.second)} · ${offsetText(alarm.first.fajrOffset ?: 0)}")
        }
    }

    /** The countdown would run on below zero; a few minutes late does no harm, so the phone may stay asleep. */
    fun redrawAfterFajr(ids: IntArray) {
        val redraw = Intent(context, FajrWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE).putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        context.getSystemService(AlarmManager::class.java).set(
            AlarmManager.RTC, nextFajr(place ?: return, now) + 1_000,
            PendingIntent.getBroadcast(context, 0, redraw, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        )
    }

    private fun nap(): RemoteViews {
        val running = alarms.firstOrNull { it.deleteAfterUse && it.isEnabled }
        return RemoteViews(context.packageName, R.layout.widget_nap).apply {
            setViewVisibility(R.id.idle, if (running == null) View.VISIBLE else View.GONE)
            setViewVisibility(R.id.running, if (running == null) View.GONE else View.VISIBLE)
            text({ it.ink }, R.id.nap_title, R.id.nap_short_text, R.id.nap_middle_text, R.id.nap_long_text, R.id.left, R.id.cancel_text)
            text({ it.muted }, R.id.until)
            listOf(R.id.nap_short_plate, R.id.nap_middle_plate, R.id.nap_long_plate, R.id.cancel_plate).forEach { plate(it) }
            setOnClickPendingIntent(android.R.id.background, open(AppRequest.SLEEP))
            listOf(
                Triple(R.id.nap_short, R.id.nap_short_text, 15), Triple(R.id.nap_middle, R.id.nap_middle_text, 25), Triple(R.id.nap_long, R.id.nap_long_text, 45)
            ).forEach { (button, label, minutes) ->
                // In the digits of the phone, like the countdown that takes their place.
                setTextViewText(label, "%d د".format(minutes))
                setOnClickPendingIntent(button, napIntent(minutes))
            }
            if (running != null) {
                val at = running.snoozedUntilMillis.takeIf { it > now } ?: running.nextTriggerMillis
                setChronometerCountDown(R.id.left, true)
                setChronometer(R.id.left, SystemClock.elapsedRealtime() + (at - now), null, true)
                setTextViewText(R.id.until, "تصحو ${time(at)}")
                setOnClickPendingIntent(R.id.cancel, napIntent(0))
            }
        }
    }

    /** Written by the same formatter as the widget's clock, so both use the digits of the phone. */
    private fun digits(millis: Long): CharSequence = DateFormat.format("h:mm", millis)
    private fun time(millis: Long) = "${digits(millis)} ${AlarmScheduler.formatTime12Hour(millis).second}"

    private fun open(request: AppRequest?): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).setAction(if (request == null) Intent.ACTION_MAIN else "com.example.${request.name}"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun napIntent(minutes: Int): PendingIntent = PendingIntent.getBroadcast(
        context, minutes,
        Intent(context, NapWidget::class.java).setAction(NapWidget.ACTION_NAP).putExtra(NapWidget.EXTRA_MINUTES, minutes),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private companion object {
        /** From this height on, in dp, there is room for two rows. */
        const val TALL = 150
    }
}
