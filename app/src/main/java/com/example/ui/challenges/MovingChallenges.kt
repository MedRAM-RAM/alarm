package com.example.ui.challenges

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmRingingService
import com.example.ui.components.TickRing
import com.example.ui.components.tap
import com.example.ui.icons.Icons
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

private const val SHAKES = 30

@Composable
internal fun ShakeChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val sensors = LocalContext.current.getSystemService(SensorManager::class.java)
    val accelerometer = remember { sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    // No sensor, no way out: such a phone gets the other wake-the-body challenge.
    if (accelerometer == null) return TapChallenge(onProgress, onSolved)

    var shakes by rememberSaveable { mutableIntStateOf(0) }
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(shakes) {
        if (shakes == 0) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        AlarmRingingService.onSolving()
        onProgress(shakes / SHAKES.toFloat())
        if (shakes >= SHAKES) onSolved()
        tilt.animateTo(if (shakes % 2 == 0) 16f else -16f, tween(70))
        tilt.animateTo(0f, tween(240, easing = Settle))
    }
    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            private var last = 0L
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                val force = abs(sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH)
                val now = SystemClock.elapsedRealtime()
                // Strong enough to need an arm, spaced so that one swing counts once.
                if (force > 9f && now - last > 180 && shakes < SHAKES) {
                    last = now
                    shakes++
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensors.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        onDispose { sensors.unregisterListener(listener) }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction("انهض وهز هاتفك بقوة")
        Spacer(Modifier.height(20.dp))
        TickRing(SHAKES, 0f, shakes / SHAKES.toFloat(), Modifier.size(208.dp), length = 20.dp, hands = false) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Shake, null, Modifier.size(48.dp).graphicsLayer { rotationZ = tilt.value }, tint = colors.onSurface)
                Spacer(Modifier.height(8.dp))
                Text((SHAKES - shakes).coerceAtLeast(0).toString(), style = clockStyle(36.sp), color = colors.onSurface)
            }
        }
    }
}

private const val TARGETS = 10

@Composable
internal fun TapChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var hits by rememberSaveable { mutableIntStateOf(0) }
    // Fractions of the free space, so the target is inside the field on every screen.
    var place by remember { mutableStateOf(Offset(.5f, .5f)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction("المس الهدف أينما انتقل")
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(
            Modifier.fillMaxWidth().height(248.dp).clip(MaterialTheme.shapes.large).background(colors.surfaceContainerHigh)
        ) {
            val at by animateOffsetAsState(place, tween(260, easing = Settle), label = "target")
            val room = with(LocalDensity.current) { Offset((maxWidth - 80.dp).toPx(), (maxHeight - 80.dp).toPx()) }
            Box(
                Modifier
                    .offset { IntOffset((room.x * at.x).roundToInt(), (room.y * at.y).roundToInt()) }
                    .size(80.dp)
                    .tap(CircleShape) {
                        hits++
                        onProgress(hits / TARGETS.toFloat())
                        if (hits == TARGETS) onSolved()
                        // Always a real move away, never a second tap on the same spot.
                        var next: Offset
                        do next = Offset(Random.nextFloat(), Random.nextFloat()) while ((next - place).getDistance() < .4f)
                        place = next
                    }
                    .background(colors.primary)
                    .semantics { contentDescription = "الهدف" },
                contentAlignment = Alignment.Center
            ) {
                Text((TARGETS - hits).coerceAtLeast(0).toString(), style = clockStyle(32.sp), color = colors.onPrimary)
            }
        }
    }
}

/** The easy way out for a gentle morning: pull the plate across, from right to left. */
@Composable
internal fun SlideChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val at = remember { Animatable(0f) }
    var solved by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.widthIn(max = 400.dp).fillMaxWidth()) {
        val travel = with(LocalDensity.current) { (maxWidth - 88.dp).toPx() }
        Box(
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(MaterialTheme.shapes.large)
                .background(colors.surfaceContainerHigh)
                .draggable(
                    rememberDraggableState { delta ->
                        if (solved) return@rememberDraggableState
                        val to = (at.value - delta / travel).coerceIn(0f, 1f)
                        scope.launch { at.snapTo(to) }
                        onProgress(to)
                        if (to == 1f) {
                            solved = true
                            onSolved()
                        }
                    },
                    Orientation.Horizontal,
                    onDragStopped = {
                        if (!solved) at.animateTo(0f, tween(420, easing = Settle)) { onProgress(value) }
                    }
                )
                .semantics {
                    contentDescription = "اسحب لإيقاف المنبه"
                    onClick("إيقاف المنبه") {
                        if (!solved) { solved = true; onSolved() }
                        true
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                "اسحب لإيقاف المنبه", Modifier.align(Alignment.Center).padding(start = 72.dp).graphicsLayer { alpha = 1f - at.value * 2f },
                style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant
            )
            Box(
                Modifier
                    .offset { IntOffset((4.dp.toPx() + travel * at.value).roundToInt(), 0) }
                    .size(width = 80.dp, height = 64.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(colors.primary),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Onward, null, Modifier.size(28.dp), tint = colors.onPrimary) }
        }
    }
}
