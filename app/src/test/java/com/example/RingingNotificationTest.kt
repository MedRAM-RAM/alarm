package com.example

import android.app.Notification
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmNotifications
import com.example.alarm.AlarmRingingActivity
import com.example.alarm.AlarmRingingService
import com.example.alarm.Ringing
import com.example.alarm.minutesAr
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [24, 36], qualifiers = "ar-rMA-w360dp-h760dp-mdpi")
@Suppress("DEPRECATION") // Inspect the actual RemoteViews delivered to the system on both API levels.
class RingingNotificationTest {
    private val app = ApplicationProvider.getApplicationContext<FajrAlarmApplication>()
    private val alarm = AlarmEntity(
        hour = 5, minute = 0, label = "الفجر", snoozeMinutes = 7, dismissMethod = DismissMethod.MATH.name
    )

    private fun RemoteViews.inflate() = apply(app, FrameLayout(app))

    @Test fun allPhoneLayoutsOfferSnoozeAndOpenTheChallengeToStop() {
        val ring = Ringing(alarm, startedAt = 123L)
        val notification = AlarmNotifications.ringing(app, ring, onScreen = false)
        assertEquals(Notification.CATEGORY_ALARM, notification.category)
        assertNotNull(notification.fullScreenIntent)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        notification.fullScreenIntent.send()
        assertFalse(shadowOf(app).nextStartedActivity.hasExtra(AlarmRingingActivity.EXTRA_CHALLENGE_FOR))
        for (layout in listOf(notification.contentView, notification.bigContentView, notification.headsUpContentView)) {
            val view = layout.inflate()
            assertEquals(alarm.label, view.findViewById<TextView>(R.id.ring_title).text.toString())
            val stop = view.findViewById<View>(R.id.ring_stop)
            val snooze = view.findViewById<View>(R.id.ring_snooze)
            for (button in listOf(stop, snooze)) {
                assertEquals(button.layoutParams.width, button.layoutParams.height)
                assertTrue(button.layoutParams.width >= if (layout == notification.contentView) 48 else 72)
            }
            assertEquals("غفوة " + minutesAr(7), snooze.contentDescription)
            assertTrue(stop.performClick())
            val opened = shadowOf(app).nextStartedActivity
            assertEquals(AlarmRingingActivity::class.java.name, opened.component?.className)
            assertEquals(ring.startedAt, opened.getLongExtra(AlarmRingingActivity.EXTRA_CHALLENGE_FOR, -1L))
            assertNull(shadowOf(app).nextStartedService)
            assertTrue(snooze.performClick())
            assertEquals(AlarmRingingService.ACTION_SNOOZE_ALARM, shadowOf(app).nextStartedService.action)
        }
    }

    @Test fun noSnoozesDuringTestsOrAfterTheLimitAndNoBannerOverTheChallenge() {
        for (ring in listOf(Ringing(alarm, isTest = true), Ringing(alarm.copy(snoozeCount = alarm.maxSnoozes)))) {
            val notification = AlarmNotifications.ringing(app, ring, onScreen = true)
            assertNull(notification.fullScreenIntent)
            val view = notification.bigContentView.inflate()
            assertEquals(View.GONE, view.findViewById<View>(R.id.ring_snooze).visibility)
            assertEquals(View.VISIBLE, view.findViewById<View>(R.id.ring_stop).visibility)
        }
    }
}
