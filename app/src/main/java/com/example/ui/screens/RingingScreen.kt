package com.example.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmScheduler
import com.example.alarm.Ringing
import com.example.alarm.countedAr
import com.example.alarm.minutesAr
import com.example.ui.challenges.Challenge
import com.example.ui.challenges.LocalTight
import com.example.ui.components.DAY_TICKS
import com.example.ui.components.QuietButton
import com.example.ui.components.RollingText
import com.example.ui.components.TickLine
import com.example.ui.components.TickRing
import com.example.ui.components.appear
import com.example.ui.components.dayTurn
import com.example.ui.components.hourOfDay
import com.example.ui.components.rememberNow
import com.example.ui.icons.Icons
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle
import kotlinx.coroutines.delay

/** The line of ticks moves with the sound and is the progress bar: every right answer lights more of it. */
@Composable
fun RingingScreen(ringing: Ringing, wordLanguage: String, onSolved: () -> Unit, onSnooze: () -> Unit, onDone: () -> Unit) {
    var solved by rememberSaveable { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }

    AnimatedContent(
        solved,
        Modifier.background(MaterialTheme.colorScheme.background),
        transitionSpec = { fadeIn(tween(500, 200)) togetherWith fadeOut(tween(300)) },
        label = "solved"
    ) { isSolved ->
        if (isSolved) {
            Awake(ringing.isTest, seconds, onDone)
        } else {
            Awakening(ringing, { progress }, onSnooze, onDone) {
                Challenge(ringing.alarm, wordLanguage, onProgress = { progress = it.coerceIn(0f, 1f) }) {
                    if (!solved) {
                        seconds = ((SystemClock.elapsedRealtime() - ringing.startedAt) / 1000L).toInt().coerceAtLeast(1)
                        progress = 1f
                        solved = true
                        onSolved()
                    }
                }
            }
        }
    }
}

@Composable
private fun Awakening(ringing: Ringing, progress: () -> Float, onSnooze: () -> Unit, onEndTest: () -> Unit, challenge: @Composable () -> Unit) {
    // The keyboard is part of the safe area, so what is left above it is all there is.
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (maxWidth > maxHeight && maxWidth >= 560.dp) {
            val tight = maxHeight < 460.dp
            Row(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(16.dp)) {
                    Head(ringing, 64f)
                    TickLine(progress(), ringing = true)
                    Later(ringing, onSnooze, onEndTest)
                }
                Column(Modifier.weight(1.2f).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    CompositionLocalProvider(LocalTight provides tight, challenge)
                }
            }
        } else {
            val roomy = maxHeight >= 680.dp
            val digits by animateFloatAsState(if (roomy) 88f else 52f, tween(300, easing = Settle), label = "head")
            Column(
                Modifier.align(Alignment.Center).widthIn(max = 520.dp).fillMaxSize().padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(if (roomy) 32.dp else 8.dp))
                Head(ringing, digits)
                TickLine(progress(), Modifier.padding(vertical = if (roomy) 20.dp else 4.dp), ringing = true)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val tight = maxHeight < 440.dp
                    Column(
                        // In the middle when there is room, scrolling when there is not.
                        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight),
                        Arrangement.Center, Alignment.CenterHorizontally
                    ) { CompositionLocalProvider(LocalTight provides tight, challenge) }
                }
                Later(ringing, onSnooze, onEndTest, Modifier.padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun Head(ringing: Ringing, digits: Float) = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    val now by rememberNow()
    val (time, period) = AlarmScheduler.formatTime12Hour(now)
    val label = when {
        ringing.isTest -> "تجربة" + ringing.alarm.label.let { if (it.isBlank()) "" else " · $it" }
        else -> (listOf(ringing.alarm.label) + ringing.alsoDue).filter { it.isNotBlank() }.distinct().joinToString(" · ")
            .ifBlank { "حان وقت الاستيقاظ" }
    }
    RollingText(time, clockStyle(digits.sp), MaterialTheme.colorScheme.onBackground, description = "$time $period")
    Text(
        label, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun Later(ringing: Ringing, onSnooze: () -> Unit, onEndTest: () -> Unit, modifier: Modifier = Modifier) {
    val alarm = ringing.alarm
    val left = alarm.maxSnoozes - alarm.snoozeCount
    when {
        ringing.isTest -> QuietButton("إنهاء التجربة", onEndTest, modifier.fillMaxWidth(), height = 52.dp)
        ringing.canSnooze -> QuietButton(
            "غفوة " + minutesAr(alarm.snoozeMinutes) +
                if (alarm.maxSnoozes == 0) "" else " · بقيت " + countedAr(left, "واحدة", "اثنتان", "غفوات"),
            onSnooze, modifier.fillMaxWidth(), Icons.Snooze, height = 52.dp
        )
        else -> Text(
            "انتهت الغفوات، حان وقت النهوض", modifier.fillMaxWidth().padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
        )
    }
}

/** The reward: the whole day lights up around the greeting. */
@Composable
private fun Awake(isTest: Boolean, seconds: Int, onDone: () -> Unit) {
    val hour = remember { hourOfDay(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        delay(2_800)
        onDone()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().clickable(null, null, onClick = onDone).safeDrawingPadding(), contentAlignment = Alignment.Center
    ) {
        TickRing(DAY_TICKS, dayTurn(hour), 1f, Modifier.size(minOf(maxWidth - 48.dp, maxHeight - 48.dp, 360.dp)), length = 14.dp, hands = false) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (hour < 12f) "صباح الخير" else "مساء الخير", Modifier.appear(5).semantics { heading() },
                    style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    (if (isTest) "انتهت التجربة، " else "") + "حللت التحدي في " +
                        if (seconds < 60) countedAr(seconds, "ثانية", "ثانيتين", "ثوانٍ") else minutesAr(seconds / 60),
                    Modifier.appear(8).widthIn(max = 220.dp), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
                )
            }
        }
    }
}
