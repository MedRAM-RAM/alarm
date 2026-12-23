package com.example

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.ClockFace
import com.example.data.local.Look
import com.example.data.local.PrayerPlace
import com.example.data.local.RepeatDays
import com.example.data.local.ThemeMode
import com.example.data.local.UserPrefsState
import com.example.data.local.WidgetGround
import com.example.ui.components.fajrText
import com.example.widget.WidgetContent
import com.example.widget.WidgetKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** On Android 7, 8, 11 and 15: what may be set on a widget differs, and a mistake shows only when the launcher builds it. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [24, 26, 30, 35], qualifiers = "ar-rMA-w411dp-h891dp-xhdpi")
class WidgetTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val now = System.currentTimeMillis()
    private val rabat = PrayerPlace("الرباط", 34.01, -6.83, "MA")
    private val withFajr = AlarmEntity(id = 1, hour = 5, minute = 0, repeatDaysBitmask = RepeatDays.EVERY_DAY, fajrOffset = -15)
        .let { it.copy(nextTriggerMillis = AlarmScheduler.computeNextTriggerMillis(it, now, rabat)) }

    private fun show(kind: WidgetKind, height: Int, alarms: List<AlarmEntity>, place: PrayerPlace?, prefs: UserPrefsState = UserPrefsState()): View {
        val size = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, kind.width)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, kind.width * 2)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, height)
        }
        return WidgetContent(context, alarms, place, prefs, now).views(kind, size).apply(context, FrameLayout(context))
    }

    private fun View.texts(): List<String> = when {
        visibility != View.VISIBLE -> emptyList()
        this is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).texts() }
        this is TextView -> listOf(text.toString())
        else -> emptyList()
    }

    @Test fun everyWidgetIsBuiltInEveryLook() {
        val looks = Look.entries.map { UserPrefsState(widgetLook = it) } +
            ClockFace.entries.map { UserPrefsState(clockFace = it) } +
            WidgetGround.entries.flatMap { ground -> ThemeMode.entries.map { UserPrefsState(look = Look.SEA, widgetTheme = it, widgetGround = ground) } }
        for (kind in WidgetKind.entries) for (prefs in looks) show(kind, kind.height, listOf(withFajr), rabat, prefs)
        for (kind in WidgetKind.entries) for (height in listOf(60, 100, 200)) show(kind, height, emptyList(), null)
    }

    @Test fun fajrWidgetTellsTheTimeAndTheAlarm() {
        val texts = show(WidgetKind.FAJR, 200, listOf(withFajr), rabat).texts()
        assertEquals(fajrText(rabat, now), texts.take(2).joinToString(" "))
        assertTrue(texts.toString(), texts.any { it.endsWith("الرباط") } && texts.any { "قبل الفجر" in it })
        assertTrue(show(WidgetKind.FAJR, 80, emptyList(), null).texts().any { "حدد مكان الصلاة" in it })
    }

    @Test fun napWidgetOffersNapsAndThenCountsDown() {
        assertTrue("25 د" in show(WidgetKind.NAP, 80, emptyList(), null).texts())
        val nap = AlarmEntity(id = 2, hour = 1, minute = 0, deleteAfterUse = true, nextTriggerMillis = now + 60_000)
        assertTrue(show(WidgetKind.NAP, 80, listOf(nap), null).texts().any { it.startsWith("تصحو") })
    }
}
