package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.Settle
import com.example.ui.theme.hand
import com.example.ui.theme.unlit
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

/** The day as a ring of ten-minute ticks. It turns clockwise with midnight below and noon above, so the night hangs at the bottom. */
const val DAY_TICKS = 144

/** Where an hour of the day (0..24) stands on that ring, in turns from the top. */
fun dayTurn(hour: Float): Float = hour / 24f + .5f

/** How visible a tick is [turn] away from a hand: one that would touch it steps back. */
fun clearOf(turn: Float, count: Int): Float = ((abs(turn - round(turn)) * count - .55f) * 4f).coerceIn(0f, 1f)

private val QUARTERS = listOf(0f to "12 ص", 6f to "6 ص", 12f to "12 م", 18f to "6 م")

/**
 * The app's instrument: a ring of [count] ticks, lit clockwise from [start] over [span]; both are in turns from the top.
 * The lit part sweeps in when the ring appears and moves whenever its ends do.
 */
@Composable
fun TickRing(
    count: Int,
    start: Float,
    span: Float,
    modifier: Modifier = Modifier,
    length: Dp = 12.dp,
    /** Marks the two ends: a long tick where the lit part begins and the accent hand where it leads. */
    hands: Boolean = true,
    /** Small dots inside the ring, in turns. */
    dots: List<Float> = emptyList(),
    /** Names the four quarters of the day. */
    dayLabels: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val from = remember { Animatable(start) }
    val lit = remember { Animatable(0f) }
    // Always the short way round, also across the top of the ring.
    LaunchedEffect(start) { from.animateTo(from.value + (start - from.value).let { it - round(it) }, tween(900, easing = Settle)) }
    LaunchedEffect(span) { lit.animateTo(span, tween(900, easing = Settle)) }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.outline)
    val ink = colors.onBackground
    val unlit = colors.unlit
    val accent = colors.hand

    Box(
        modifier.drawWithCache {
            val r = size.minDimension / 2 - 1.dp.toPx()
            val middle = Offset(size.width / 2, size.height / 2)
            val long = length.toPx()
            fun at(turn: Float, reach: Float): Offset {
                val angle = (turn - .25f) * 2 * PI.toFloat()
                return middle + Offset(cos(angle), sin(angle)) * reach
            }
            val outer = Array(count) { at(it / count.toFloat(), r) }
            val inner = Array(count) { at(it / count.toFloat(), r - long) }
            val names = if (dayLabels) {
                QUARTERS.map { (hour, name) ->
                    val text = measurer.measure(name, labelStyle)
                    // Far enough in for the hand to point at a name without touching it.
                    text to at(dayTurn(hour), r - long - 30.dp.toPx()) - Offset(text.size.width / 2f, text.size.height / 2f)
                }
            } else {
                emptyList()
            }
            onDrawBehind {
                val begin = from.value
                val reach = lit.value
                repeat(count) { i ->
                    // The hair more keeps a tick that sits exactly at the start from rounding to the far end.
                    val behind = (i / count.toFloat() - begin + 1e-4f).mod(1f)
                    val on = if (reach >= 1f) 1f else ((reach - behind) * count + .5f).coerceIn(0f, 1f)
                    val clear = if (hands) minOf(clearOf(behind, count), clearOf(behind - reach, count)) else 1f
                    drawLine(lerp(unlit, ink, on), outer[i], inner[i], 2.dp.toPx(), alpha = clear)
                }
                dots.forEach { drawCircle(colors.onSurfaceVariant, 2.5f.dp.toPx(), at(it, r - long - 9.dp.toPx())) }
                names.forEach { (text, corner) -> drawText(text, topLeft = corner) }
                if (hands) {
                    drawLine(ink, at(begin, r), at(begin, r - long - 5.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
                    val shown = (reach * count).coerceIn(0f, 1f)
                    drawLine(
                        accent, at(begin + reach, r + 1.dp.toPx()), at(begin + reach, r - long - 11.dp.toPx()), 4.dp.toPx(), StrokeCap.Round, alpha = shown
                    )
                }
            }
        },
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** The same ticks in a line across the page, lit from the start side. While [ringing] they move like the sound they stand for. */
@Composable
fun TickLine(progress: Float, modifier: Modifier = Modifier, ringing: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val ink = colors.onBackground
    val unlit = colors.unlit
    val accent = colors.hand
    val lit by animateFloatAsState(progress, tween(420, easing = Settle), label = "progress")
    val loud by animateFloatAsState(if (ringing) 1f else 0f, tween(500), label = "loud")
    val phase = if (ringing) {
        rememberInfiniteTransition(label = "sound").animateFloat(0f, 1f, infiniteRepeatable(tween(1_500, easing = LinearEasing)), label = "phase")
    } else {
        null
    }
    Spacer(
        modifier.fillMaxWidth().height(44.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }.drawBehind {
            val count = (size.width / 7.dp.toPx()).toInt()
            val gap = size.width / count
            repeat(count) { i ->
                val away = abs(i + .5f - count / 2f) / (count / 2f)
                val wave = .5f + .5f * sin(2 * PI.toFloat() * (away * 2.5f - (phase?.value ?: 0f)))
                val tall = (12.dp.toPx() + 28.dp.toPx() * loud * wave * (1f - away * away)) / 2
                val x = size.width - gap * (i + .5f) // right to left
                val on = (lit * count - i).coerceIn(0f, 1f)
                // The accent leads the way, the rest of what is done is lit.
                val head = on > 0f && lit * count - i <= 1f && lit < 1f
                drawLine(if (head) accent else lerp(unlit, ink, on), Offset(x, size.height / 2 - tall), Offset(x, size.height / 2 + tall), 2.dp.toPx())
            }
        }
    )
}

/** A ruler pulled under a fixed hand: one tick is one minute, and larger numbers lie to the left. */
@Composable
fun TickRuler(value: Int, range: IntRange, onValue: (Int) -> Unit, description: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val report by rememberUpdatedState(onValue)
    val gap = with(LocalDensity.current) { 11.dp.toPx() }
    val at = remember { Animatable(value.toFloat()).apply { updateBounds(range.first.toFloat(), range.last.toFloat()) } }
    var pulled by remember { mutableStateOf(false) }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.outline)
    val ink = colors.onSurface
    val accent = colors.hand

    fun moved() {
        val now = at.value.roundToInt()
        if (now != value) {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
            report(now)
        }
    }
    val follow by rememberUpdatedState(::moved)
    LaunchedEffect(value) { if (!pulled && at.value.roundToInt() != value) at.animateTo(value.toFloat(), tween(420, easing = Settle)) }

    Spacer(
        modifier
            .fillMaxWidth()
            .height(76.dp)
            .draggable(
                rememberDraggableState { delta -> scope.launch { at.snapTo(at.value + delta / gap); follow() } },
                Orientation.Horizontal,
                onDragStarted = { pulled = true },
                onDragStopped = { velocity ->
                    at.animateDecay(velocity / gap, exponentialDecay(1.6f)) { follow() }
                    at.animateTo(round(at.value), tween(180, easing = Settle))
                    follow()
                    pulled = false
                }
            )
            .semantics {
                contentDescription = description
                stateDescription = value.toString()
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), range.first.toFloat()..range.last.toFloat(), range.last - range.first - 1)
                setProgress { report(it.roundToInt().coerceIn(range)); true }
            }
            .drawWithCache {
                val names = (range.first..range.last).filter { it % 15 == 0 || it == range.first }
                    .associateWith { measurer.measure(it.toString(), labelStyle) }
                onDrawBehind {
                    val middle = size.width / 2
                    val shown = (middle / gap).toInt() + 1
                    val top = 14.dp.toPx()
                    val here = at.value
                    for (minute in (here.toInt() - shown).coerceAtLeast(range.first)..(here.toInt() + shown).coerceAtMost(range.last)) {
                        val x = middle - (minute - here) * gap
                        // Fades out towards both ends, where the ruler goes on.
                        val near = 1f - (abs(x - middle) / middle).coerceAtMost(1f).let { it * it }
                        val tall = (if (minute % 15 == 0) 24 else if (minute % 5 == 0) 17 else 11).dp.toPx()
                        drawLine(ink, Offset(x, top), Offset(x, top + tall), 2.dp.toPx(), alpha = near * if (minute % 5 == 0) .8f else .3f)
                        names[minute]?.let { drawText(it, alpha = near, topLeft = Offset(x - it.size.width / 2f, top + 34.dp.toPx())) }
                    }
                    drawLine(accent, Offset(middle, 2.dp.toPx()), Offset(middle, top + 30.dp.toPx()), 4.dp.toPx(), StrokeCap.Round)
                }
            }
    )
}
