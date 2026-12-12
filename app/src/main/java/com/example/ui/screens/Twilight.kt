package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.*
import com.example.ui.NextAlarmInfo
import java.util.Calendar
import java.util.Locale
import kotlin.math.*
import kotlinx.coroutines.delay

@Composable
internal fun Stars() {
    val phase by rememberInfiniteTransition(label = "sky").animateFloat(
        0f, 6.283185f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "stars"
    )
    Canvas(Modifier.fillMaxSize()) {
        repeat(46) { i ->
            val point = Offset(size.width * ((i * 73) % 101) / 101, size.height * ((i * 37) % 83) / 170)
            drawCircle(Color.White.copy(.48f + .4f * sin(phase + i)), (.55f + i % 3 * .23f).dp.toPx(), point)
        }
    }
}

@Composable
internal fun TwilightClock(next: NextAlarmInfo?) {
    var now by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = Calendar.getInstance()
            delay(1000L - now.get(Calendar.MILLISECOND))
        }
    }
    val hour = now.get(Calendar.HOUR_OF_DAY)
    val minute = now.get(Calendar.MINUTE)
    val second = now.get(Calendar.SECOND)
    val diameter = (LocalConfiguration.current.screenHeightDp * .36f).coerceIn(185f, 330f).dp
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(diameter).padding(6.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2
                fun point(tick: Float, length: Float): Offset {
                    val a = tick * PI / 30
                    return center + Offset(sin(a).toFloat(), -cos(a).toFloat()) * (r * length)
                }
                drawCircle(Brush.verticalGradient(listOf(Color.White.copy(.11f), Color(0x44260947))), r)
                drawCircle(Color.White.copy(.72f), r, style = Stroke(1.dp.toPx()))
                repeat(60) {
                    val major = it % 5 == 0
                    drawLine(Color.White.copy(if (major) .98f else .57f),
                        point(it.toFloat(), .95f), point(it.toFloat(), if (major) .85f else .91f),
                        if (major) 2.dp.toPx() else 1.dp.toPx(), StrokeCap.Round)
                }
                drawLine(Color.White, center, point(hour % 12 * 5 + minute / 12f, .49f), 6.dp.toPx(), StrokeCap.Round)
                drawLine(Color.White, center, point(minute + second / 60f, .76f), 3.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0xFFFFAC68), point(second.toFloat(), -.13f), point(second.toFloat(), .81f), 1.6.dp.toPx())
                drawCircle(Color.White, 6.dp.toPx())
                drawCircle(Color(0xFF873AC4), 2.dp.toPx())
            }
            Text(String.format(Locale.US, "%02d:%02d", hour, minute),
                Modifier.offset(y = diameter * .265f).background(Color(0xAD37134E), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                color = Color.White, fontSize = 21.sp)
        }
        Spacer(Modifier.height(32.dp))
        Text(if (next == null) "لا يوجد منبّه مفعّل" else "المنبّه القادم  ·  ${next.timeText} ${next.periodText}  ·  ${next.remainingText}",
            Modifier.background(Color(0xC42A123D), CircleShape).padding(horizontal = 16.dp, vertical = 7.dp),
            color = Color.White, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun TwilightDock(modifier: Modifier, nap: () -> Unit, add: () -> Unit, settings: () -> Unit) {
    Row(modifier.fillMaxWidth()
        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF31B092D), Color(0xFF150824))))
        .padding(top = 20.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        Orb(Icons.Filled.Settings, "الإعدادات والإحصائيات", settings)
        Orb(Icons.Filled.Add, "إضافة منبه", add, true)
        Orb(Icons.Filled.Bedtime, "قيلولة", nap)
    }
}

@Composable
private fun Orb(icon: ImageVector, title: String, click: () -> Unit, primary: Boolean = false) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed) 1f else 0f, label = "press")
    val tones = if (primary) listOf(Color(0xFFF4DFFF), Color(0xFFBC84FF))
        else listOf(Color(0xFF654580), Color(0xFF352046))
    Box(Modifier.size(if (primary) 72.dp else 54.dp)
        .then(if (primary) Modifier.testTag("add_alarm_fab") else Modifier)
        .shadow(8.dp, CircleShape).background(if (primary) Color(0xFF7944A8) else Color(0xFF241032), CircleShape)
        .clip(CircleShape).clickable(source, null, onClick = click)
        .padding(top = (4 * depth).dp, bottom = (5 - 4 * depth).dp)
        .background(Brush.verticalGradient(tones), CircleShape).border(1.dp, Color.White.copy(.4f), CircleShape),
        contentAlignment = Alignment.Center) {
        Icon(icon, title, Modifier.size(if (primary) 38.dp else 25.dp),
            tint = if (primary) Color(0xFF35144B) else Color.White)
    }
}
