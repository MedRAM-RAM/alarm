package com.example.ui.screens

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.ClockFace
import com.example.ui.components.AnalogClock
import com.example.ui.components.Dates
import com.example.ui.components.IconAction
import com.example.ui.components.RollingText
import com.example.ui.components.TickRing
import com.example.ui.components.rememberNow
import com.example.ui.icons.Icons
import com.example.ui.theme.FajrAlarmTheme
import com.example.ui.theme.LocalClockFace
import com.example.ui.theme.clockStyle
import kotlinx.coroutines.delay

/** A clock for the bedside: true black, always on, and one tap away from almost dark. */
@Composable
fun NightstandScreen(alarms: List<AlarmEntity>, onClose: () -> Unit) {
    val activity = LocalActivity.current
    val now by rememberNow()
    var dim by rememberSaveable { mutableStateOf(false) }
    var controls by rememberSaveable { mutableStateOf(true) }
    val light by animateFloatAsState(if (dim) .3f else 1f, tween(500), label = "light")
    val shown by animateFloatAsState(if (controls) 1f else 0f, tween(500), label = "controls")

    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.setBrightness(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        }
    }
    LaunchedEffect(dim) {
        // The screen itself goes down too, not only the drawing on it.
        activity?.setBrightness(if (dim) .01f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }
    LaunchedEffect(controls, dim) {
        delay(4_000)
        controls = false
    }

    // Dark at any hour, whatever theme the rest of the app is in.
    FajrAlarmTheme(darkTheme = true) {
        val colors = MaterialTheme.colorScheme
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(null, null, onClickLabel = if (dim) "رفع الإضاءة" else "خفض الإضاءة") {
                    if (controls) dim = !dim
                    controls = true
                },
            contentAlignment = Alignment.Center
        ) {
            val (time, period) = AlarmScheduler.formatTime12Hour(now)
            val minutes = (now / 60_000L).toInt()
            val ring = minOf(maxWidth - 48.dp, maxHeight - 48.dp, 520.dp)
            val calm = Modifier
                // A few pixels every minute, so nothing ever burns into an OLED screen.
                .offset { IntOffset(((minutes % 9) - 4) * 3, ((minutes / 9 % 9) - 4) * 3) }
                .graphicsLayer { alpha = light }
            val next = AlarmScheduler.nextRing(alarms, now)?.second
            val written = @Composable {
                Text(Dates.full(now), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                if (next != null) {
                    val (ringTime, half) = AlarmScheduler.formatTime12Hour(next)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Alarm, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
                        Text("${Dates.relativeDay(next, now)} $ringTime $half", style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    }
                }
            }
            if (LocalClockFace.current == ClockFace.HANDS) {
                if (maxWidth > maxHeight) {
                    Row(calm, Arrangement.spacedBy(48.dp), Alignment.CenterVertically) {
                        AnalogClock(now, next, Modifier.size(ring))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) { written() }
                    }
                } else {
                    Column(calm, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                        AnalogClock(now, next, Modifier.padding(bottom = 28.dp).size(ring * .9f))
                        written()
                    }
                }
            } else {
                // The minute hand of the hour, one tick for each minute gone.
                TickRing(60, 0f, time.substringAfter(':').toInt() / 60f, calm.size(ring), length = 14.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val digits = with(LocalDensity.current) { (ring * .25f).toSp() }
                        RollingText(time, clockStyle(digits, FontWeight.Light), colors.onBackground, description = "$time $period")
                        written()
                    }
                }
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp).graphicsLayer { alpha = shown }) {
                IconAction(Icons.Close, "إغلاق ساعة السرير", onClose, Modifier.align(Alignment.TopStart))
                Text(
                    if (dim) "المس الشاشة لرفع الإضاءة" else "المس الشاشة لخفض الإضاءة",
                    Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant
                )
            }
        }
    }
}

private fun Activity.setBrightness(value: Float) {
    window.attributes = window.attributes.apply { screenBrightness = value }
}
