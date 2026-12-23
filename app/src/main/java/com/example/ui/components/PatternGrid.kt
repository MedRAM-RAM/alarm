package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.toSize
import com.example.alarm.AlarmChallengeGenerator
import com.example.ui.theme.hand
import com.example.ui.theme.positive
import kotlinx.coroutines.delay

/** Nine points to draw through. [trace] is a path to follow, with a light running along it to show the way. */
@Composable
fun PatternGrid(
    trace: List<Int>,
    onDrawn: (List<Int>) -> Unit,
    modifier: Modifier = Modifier,
    /** True or false right after a drawing was judged, null while there is nothing to say. */
    verdict: Boolean? = null
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val drawn = remember { mutableStateListOf<Int>() }
    var finger by remember { mutableStateOf<Offset?>(null) }
    val report by rememberUpdatedState(onDrawn)

    // The finished line stays long enough to see whether it was right.
    LaunchedEffect(finger == null, verdict) {
        if (finger == null && verdict != true) {
            delay(500)
            drawn.clear()
        }
    }
    val guiding = trace.size > 1 && drawn.isEmpty()
    val light = if (guiding) {
        rememberInfiniteTransition(label = "guide").animateFloat(
            0f, 1f, infiniteRepeatable(tween(420 * trace.size + 700, easing = LinearEasing), RepeatMode.Restart), label = "light"
        )
    } else {
        null
    }
    val ink = when (verdict) {
        true -> colors.positive
        false -> colors.error
        null -> colors.onSurface
    }

    Canvas(
        modifier
            .aspectRatio(1f)
            .semantics { contentDescription = "شبكة النمط، تسع نقاط" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun reach(at: Offset) {
                        finger = at
                        val hit = nodeAt(at, size.toSize()) ?: return
                        if (hit in drawn) return
                        drawn.lastOrNull()
                            ?.let { AlarmChallengeGenerator.middleNodeIfAny(it, hit) }
                            ?.takeIf { it !in drawn }
                            ?.let(drawn::add)
                        drawn.add(hit)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    val down = awaitFirstDown()
                    // Consumed from the first touch, so the page behind never scrolls instead.
                    down.consume()
                    drawn.clear()
                    reach(down.position)
                    drag(down.id) {
                        it.consume()
                        reach(it.position)
                    }
                    finger = null
                    if (drawn.isNotEmpty()) report(drawn.toList())
                }
            }
    ) {
        val nodes = List(9) { node(it, size) }
        val unit = size.minDimension
        if (trace.size > 1) path(trace.map(nodes::get), colors.onSurface.copy(alpha = .22f), unit * .026f)
        light?.let {
            // Rests at the end for a moment before starting over.
            val along = (it.value * (420f * trace.size + 700f) / 420f).coerceAtMost(trace.lastIndex.toFloat())
            val from = along.toInt().coerceAtMost(trace.lastIndex - 1)
            drawCircle(colors.hand, unit * .036f, lerp(nodes[trace[from]], nodes[trace[from + 1]], along - from))
        }
        if (drawn.isNotEmpty()) path(drawn.map(nodes::get) + listOfNotNull(finger), ink, unit * .032f)
        nodes.forEachIndexed { i, at ->
            val on = i in drawn
            if (on) drawCircle(ink.copy(alpha = .16f), unit * .085f, at)
            if (guiding && i == trace.first()) drawCircle(colors.hand.copy(alpha = .22f), unit * .085f, at)
            drawCircle(if (on) ink else if (i in trace) colors.onSurface else colors.outline, unit * (if (on) .042f else .032f), at)
        }
    }
}

private fun DrawScope.path(points: List<Offset>, color: Color, width: Float) =
    points.zipWithNext { a, b -> drawLine(color, a, b, width, StrokeCap.Round) }

private fun node(index: Int, size: Size) = Offset(
    size.width * (.16f + .34f * (index % 3)),
    size.height * (.16f + .34f * (index / 3))
)

private fun nodeAt(at: Offset, size: Size): Int? =
    (0..8).firstOrNull { (at - node(it, size)).getDistance() < size.minDimension * .13f }
