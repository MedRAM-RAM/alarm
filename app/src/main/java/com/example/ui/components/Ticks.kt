package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.alarm.AlarmScheduler
import com.example.data.local.ClockFace
import com.example.ui.theme.LocalClockFace
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle
import com.example.ui.theme.hand
import com.example.ui.theme.unlit
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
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

/** How far out a face reaches in the direction of [turn]: only the square one has corners. */
internal fun ClockFace.reach(turn: Float): Float {
    if (this != ClockFace.SQUARE) return 1f
    val angle = turn * 2 * PI.toFloat()
    return (abs(cos(angle)).pow(5) + abs(sin(angle)).pow(5)).pow(-.2f)
}

/** Follows a turn the short way round, also across the top of the dial. */
@Composable
private fun rememberTurn(turn: Float): Animatable<Float, AnimationVector1D> {
    val at = remember { Animatable(turn) }
    LaunchedEffect(turn) { at.animateTo(at.value + (turn - at.value).let { it - round(it) }, tween(900, easing = Settle)) }
    return at
}

/**
 * The app's instrument: a ring of [count] ticks, lit clockwise from [start] over [span]; both are in turns from the top.
 * The lit part sweeps in when the ring appears and moves whenever its ends do. [face] is how the ring is drawn; a clock
 * with hands is an [AnalogClock], so a ring that only counts keeps its ticks there.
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
    face: ClockFace = LocalClockFace.current,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val from = rememberTurn(start)
    val lit = remember { Animatable(0f) }
    LaunchedEffect(span) { lit.animateTo(span, tween(900, easing = Settle)) }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.outline)
    val ink = colors.onBackground
    val unlit = colors.unlit
    val accent = colors.hand

    Box(
        modifier.drawWithCache {
            // On the small dials of the settings everything is finer.
            val unit = (size.minDimension / 160.dp.toPx()).coerceAtMost(1f).dp.toPx()
            val r = size.minDimension / 2 - 1.dp.toPx()
            val middle = Offset(size.width / 2, size.height / 2)
            val long = length.toPx() * if (face == ClockFace.RAYS) 1.5f else 1f
            fun at(turn: Float, inward: Float): Offset {
                val angle = (turn - .25f) * 2 * PI.toFloat()
                return middle + Offset(cos(angle), sin(angle)) * (r * face.reach(turn) - inward)
            }
            // Dots and rays need more room than ticks, so a crowded ring gets fewer of them.
            val marks = when {
                count <= 72 -> count
                face == ClockFace.DOTS -> count / 2
                face == ClockFace.RAYS -> count / 3
                else -> count
            }
            val outer = Array(marks) { at(it / marks.toFloat(), 0f) }
            val inner = Array(marks) { at(it / marks.toFloat(), if (face == ClockFace.RAYS && it % 2 == 1) long * .6f else long) }
            val names = if (dayLabels) {
                QUARTERS.map { (hour, name) ->
                    val text = measurer.measure(name, labelStyle)
                    // Far enough in for the hand to point at a name without touching it.
                    text to at(dayTurn(hour), long + 30.dp.toPx()) - Offset(text.size.width / 2f, text.size.height / 2f)
                }
            } else {
                emptyList()
            }
            val band = 8 * unit
            onDrawBehind {
                val begin = from.value
                val reach = lit.value
                if (face == ClockFace.ARC) {
                    val corner = middle - Offset(r - band / 2, r - band / 2)
                    val box = Size(2 * r - band, 2 * r - band)
                    drawCircle(unlit, r - band / 2, middle, style = Stroke(band))
                    if (reach > 0f) drawArc(ink, begin * 360 - 90, reach * 360, false, corner, box, style = Stroke(band, cap = StrokeCap.Round))
                } else {
                    repeat(marks) { i ->
                        // The hair more keeps a tick that sits exactly at the start from rounding to the far end.
                        val behind = (i / marks.toFloat() - begin + 1e-4f).mod(1f)
                        val on = if (reach >= 1f) 1f else ((reach - behind) * marks + .5f).coerceIn(0f, 1f)
                        val clear = if (hands) minOf(clearOf(behind, marks), clearOf(behind - reach, marks)) else 1f
                        val color = lerp(unlit, ink, on)
                        when (face) {
                            ClockFace.DOTS -> drawCircle(color, (2 + .8f * on) * unit, (outer[i] + inner[i]) / 2f, alpha = clear)
                            ClockFace.RAYS -> drawLine(color, outer[i], inner[i], 4 * unit, StrokeCap.Round, alpha = clear)
                            else -> drawLine(color, outer[i], inner[i], 2 * unit, alpha = clear)
                        }
                    }
                }
                dots.forEach { drawCircle(colors.onSurfaceVariant, 2.5f * unit, at(it, long + 9.dp.toPx())) }
                names.forEach { (text, corner) -> drawText(text, topLeft = corner) }
                if (hands) {
                    val shown = (reach * marks).coerceIn(0f, 1f)
                    val end = begin + reach
                    when (face) {
                        ClockFace.DOTS -> {
                            drawCircle(ink, 5 * unit, at(begin, long / 2))
                            drawCircle(accent, 7 * unit, at(end, long / 2), alpha = shown)
                        }
                        ClockFace.ARC -> {
                            drawCircle(ink, 7 * unit, at(begin, band / 2))
                            drawCircle(accent, 9 * unit, at(end, band / 2), alpha = shown)
                        }
                        else -> {
                            val thick = if (face == ClockFace.RAYS) 2 * unit else 0f
                            drawLine(ink, at(begin, 0f), at(begin, long + 5 * unit), 3 * unit + thick, StrokeCap.Round)
                            drawLine(accent, at(end, -1 * unit), at(end, long + 11 * unit), 4 * unit + thick, StrokeCap.Round, alpha = shown)
                        }
                    }
                }
            }
        },
        contentAlignment = Alignment.Center,
        content = content
    )
}

/** A clock with hands. As on an old alarm clock, a third one in the accent points at the time it will ring. */
@Composable
fun AnalogClock(now: Long, alarm: Long?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val hour = rememberTurn(hourOfDay(now) / 12)
    val minute = rememberTurn(hourOfDay(now) % 1f)
    val rings = rememberTurn(if (alarm == null) 0f else hourOfDay(alarm) / 12)
    val measurer = rememberTextMeasurer()
    val ink = colors.onBackground
    val (time, period) = AlarmScheduler.formatTime12Hour(now)
    Spacer(
        modifier.semantics { contentDescription = "الساعة $time $period" }.drawWithCache {
            val unit = (size.minDimension / 160.dp.toPx()).coerceAtMost(1f).dp.toPx()
            val r = size.minDimension / 2 - 1.dp.toPx()
            val middle = Offset(size.width / 2, size.height / 2)
            fun at(turn: Float, reach: Float): Offset {
                val angle = (turn - .25f) * 2 * PI.toFloat()
                return middle + Offset(cos(angle), sin(angle)) * reach
            }
            val numbers = if (r < 80.dp.toPx()) emptyList() else {
                val style = clockStyle((r * .17f).toSp()).copy(color = ink)
                (1..12).map { n -> measurer.measure(n.toString(), style).let { it to at(n / 12f, r * .77f) - Offset(it.size.width / 2f, it.size.height / 2f) } }
            }
            onDrawBehind {
                repeat(60) { i ->
                    val full = i % 5 == 0
                    drawLine(if (full) ink else colors.unlit, at(i / 60f, r), at(i / 60f, r - (if (full) 12 else 7) * unit), (if (full) 3 else 2) * unit)
                }
                numbers.forEach { (text, corner) -> drawText(text, topLeft = corner) }
                if (alarm != null) drawLine(colors.hand, at(rings.value, -r * .12f), at(rings.value, r * .6f), 3 * unit, StrokeCap.Round)
                drawLine(ink, middle, at(hour.value, r * .46f), 8 * unit, StrokeCap.Round)
                drawLine(ink, at(minute.value, -r * .12f), at(minute.value, r * .84f), 4 * unit, StrokeCap.Round)
                drawCircle(ink, 7 * unit, middle)
                drawCircle(if (alarm != null) colors.hand else colors.background, 3 * unit, middle)
            }
        }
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

/** A ruler pulled under a fixed hand: one tick is one minute, and larger numbers lie to the left. Both sides of zero count up from it. */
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
                    .associateWith { measurer.measure(abs(it).toString(), labelStyle) }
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
