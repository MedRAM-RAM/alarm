package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.alarm.Ringing
import com.example.alarm.minutesAr
import com.example.ui.components.RollingText
import com.example.ui.components.TickRing
import com.example.ui.components.rememberNow
import com.example.ui.components.tap
import com.example.ui.icons.Icons
import com.example.ui.theme.clockStyle
import com.example.ui.theme.hand

/** Keep the keyboard, sensors and timed memory challenges asleep until the user chooses to stop. */
@Composable
internal fun RingingActions(ringing: Ringing, onStopRequest: () -> Unit, onSnooze: () -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        val scroll = rememberScrollState()
        if (maxWidth > maxHeight && maxWidth >= 520.dp) {
            val dial = minOf(maxWidth * .42f, maxHeight * .9f, 380.dp)
            Row(Modifier.widthIn(max = 880.dp).fillMaxWidth(), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
                RingingDial(ringing.title, dial)
                RingingButtons(ringing, onStopRequest, onSnooze, Modifier.weight(1f).verticalScroll(scroll))
            }
        } else {
            val dial = minOf(maxWidth, maxHeight * .5f, 380.dp)
            Column(
                Modifier.widthIn(max = 440.dp).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy((maxHeight * .1f).coerceIn(20.dp, 84.dp)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RingingDial(ringing.title, dial)
                RingingButtons(ringing, onStopRequest, onSnooze, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RingingDial(title: String, diameter: Dp) {
    val now by rememberNow()
    val (time, period) = AlarmScheduler.formatTime12Hour(now)
    val colors = MaterialTheme.colorScheme
    val digits = with(LocalDensity.current) { (diameter * .25f).toSp() }
    TickRing(60, 0f, time.substringAfter(':').toInt() / 60f, Modifier.size(diameter), length = diameter * .045f) {
        Column(
            Modifier.fillMaxWidth(.76f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.BellRing, null, Modifier.size(diameter * .09f), tint = colors.hand)
            RollingText(time, clockStyle(digits), colors.onBackground, description = "$time $period")
            Text(
                title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                color = colors.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RingingButtons(ringing: Ringing, onStopRequest: () -> Unit, onSnooze: () -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val gap = minOf(40.dp, maxWidth * .1f)
        val size = minOf((maxWidth - gap) / 2, 148.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                RoundAction(
                    stringResource(R.string.ring_stop), ringing.alarm.getDismissMethodEnum().titleAr,
                    Icons.Power, size, primary = true, onClick = onStopRequest
                )
                if (ringing.canSnooze) {
                    RoundAction(
                        stringResource(R.string.ring_snooze), minutesAr(ringing.alarm.snoozeMinutes),
                        Icons.Snooze, size, primary = false, onClick = onSnooze
                    )
                }
            }
            if (!ringing.canSnooze) {
                Text(
                    "انتهت الغفوات", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun RoundAction(label: String, detail: String, icon: ImageVector, size: Dp, primary: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (primary) colors.onTertiary else colors.onSurface
    Column(Modifier.width(size), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.size(size)
                .tap(CircleShape, onClick = onClick)
                .semantics { stateDescription = detail }
                .background(if (primary) colors.hand else colors.surfaceContainerHigh)
                .border(1.dp, colors.onSurface.copy(alpha = .22f), CircleShape),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, null, Modifier.size(size * .31f), tint = ink)
            Text(label, style = MaterialTheme.typography.titleLarge, color = ink, maxLines = 1)
        }
        Text(
            detail, Modifier.padding(top = 10.dp).clearAndSetSemantics {},
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center
        )
    }
}
