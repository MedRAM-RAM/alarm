package com.example

import android.app.Notification
import android.app.NotificationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmNotifications
import com.example.alarm.AlarmRingingService
import com.example.alarm.Ringing
import com.example.alarm.minutesAr
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WatchTest {
    private val app = ApplicationProvider.getApplicationContext<FajrAlarmApplication>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val alarm = AlarmEntity(id = 1, hour = 5, minute = 0, label = "صلاة الفجر", snoozeMinutes = 10)

    private fun onWatch(): Notification? = shadowOf(manager).getNotification(AlarmNotifications.WATCH_ID)
    private val Notification.text get() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()
    private val Notification.buttons get() = actions.orEmpty().map { it.title.toString() }

    private fun pass(seconds: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds))

    @Test
    fun watchBuzzesUntilTheAlarmIsStoppedFromIt() {
        runBlocking { app.container.userPreferencesRepository.setWatchAlertsEnabled(true) }
        pass(60) // Right after the start of the phone the clock is still near the last touch, at zero.
        AlarmRingingService.test(app, alarm.copy(dismissMethod = DismissMethod.SLIDE.name))
        val service = Robolectric.buildService(AlarmRingingService::class.java, shadowOf(app).nextStartedService).create().startCommand(0, 1)
        repeat(100) { if (onWatch() == null) { pass(0); Thread.sleep(20) } }

        val first = onWatch()!!
        // Watches skip what is ongoing, cannot be cleared, or is local, and only buzz for what the phone buzzes for.
        val kept = Notification.FLAG_ONGOING_EVENT or Notification.FLAG_NO_CLEAR or Notification.FLAG_LOCAL_ONLY or Notification.FLAG_FOREGROUND_SERVICE
        assertEquals(0, first.flags and kept)
        assertTrue(manager.getNotificationChannel(first.channelId).shouldVibrate())
        assertEquals(listOf("إيقاف"), first.buttons)

        pass(10)
        assertTrue(onWatch()!!.text.endsWith("التنبيه 2"))

        first.actions.single().actionIntent.send()
        service.get().onStartCommand(shadowOf(app).nextStartedService, 0, 2)
        pass(20)
        assertNull(onWatch())
        assertNull(AlarmRingingService.ringing.value)
    }

    @Test
    fun challengeIsLeftToThePhone() {
        AlarmNotifications.buzzWatch(app, Ringing(alarm.copy(dismissMethod = DismissMethod.MATH.name)), 1)
        assertEquals(listOf("غفوة ${minutesAr(10)}"), onWatch()!!.buttons)
    }
}
