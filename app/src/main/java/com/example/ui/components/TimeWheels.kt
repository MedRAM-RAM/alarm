package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.Give
import com.example.ui.theme.clockStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val ROW = 64.dp

/**
 * Hour and minute wheels with a morning/evening pair. The hour wheel really has 24 stops, so rolling
 * past 11 crosses into the afternoon by itself. Laid out left to right, the way a clock reads.
 */
@Composable
fun TimeWheels(hour: Int, minute: Int, onChange: (hour: Int, minute: Int) -> Unit, modifier: Modifier = Modifier) {
    val currentHour by rememberUpdatedState(hour)
    val currentMinute by rememberUpdatedState(minute)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HalfDay("ص", "صباحاً", hour < 12) { if (currentHour >= 12) onChange(currentHour - 12, currentMinute) }
                HalfDay("م", "مساءً", hour >= 12) { if (currentHour < 12) onChange(currentHour + 12, currentMinute) }
            }
            Spacer(Modifier.width(12.dp))
            Wheel(24, hour, "الساعة", Alignment.CenterEnd, { if (it % 12 == 0) "12" else (it % 12).toString() }) { onChange(it, currentMinute) }
            Text(":", style = clockStyle(56.sp), color = MaterialTheme.colorScheme.onBackground)
            Wheel(60, minute, "الدقيقة", Alignment.CenterStart, { it.toString().padStart(2, '0') }) { onChange(currentHour, it) }
            // Balances the pair on the other side, so the colon sits on the centre line.
            Spacer(Modifier.width(56.dp))
        }
    }
}

@Composable
private fun HalfDay(text: String, description: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val plate by animateColorAsState(if (selected) colors.primary else colors.primary.copy(alpha = 0f), tween(180), label = "half")
    val ink by animateColorAsState(if (selected) colors.onPrimary else colors.onSurfaceVariant, tween(180), label = "half_text")
    Box(
        Modifier
            .size(44.dp)
            .selectable(selected, null, Give(MaterialTheme.shapes.small, colors.primary), role = Role.RadioButton, onClick = onClick)
            .clip(MaterialTheme.shapes.small)
            .background(plate)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { Text(text, style = MaterialTheme.typography.titleMedium, color = ink) }
}

@Composable
private fun Wheel(
    count: Int,
    value: Int,
    name: String,
    /** The digits lean on the colon, whichever side it is on. */
    lean: Alignment,
    label: (Int) -> String,
    onValue: (Int) -> Unit
) {
    val rounds = 200
    val state = rememberLazyListState(rounds / 2 * count + value)
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val row = with(LocalDensity.current) { ROW.toPx() }
    val report by rememberUpdatedState(onValue)
    val centered = remember(state, row) {
        derivedStateOf { state.firstVisibleItemIndex + (state.firstVisibleItemScrollOffset / row).roundToInt() }
    }

    LaunchedEffect(state) {
        snapshotFlow { centered.value }.distinctUntilChanged().drop(1).collect {
            // Ticks and reports only under a finger; a value set from outside is already known.
            if (state.isScrollInProgress) {
                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                report(it % count)
            }
        }
    }
    // A value set from elsewhere waits for the finger, so the two never fight over the wheel.
    LaunchedEffect(value, state.isScrollInProgress) {
        val shown = centered.value % count
        if (!state.isScrollInProgress && shown != value) {
            val distance = (value - shown).mod(count).let { if (it > count / 2) it - count else it }
            state.scrollToItem(centered.value + distance)
        }
    }

    LazyColumn(
        Modifier
            .height(ROW * 3)
            .width(80.dp)
            .clearAndSetSemantics {
                contentDescription = name
                stateDescription = label(value)
                progressBarRangeInfo = ProgressBarRangeInfo(value.toFloat(), 0f..(count - 1f), count - 2)
                setProgress { report(it.roundToInt().mod(count)); true }
            },
        state = state,
        contentPadding = PaddingValues(vertical = ROW),
        flingBehavior = rememberSnapFlingBehavior(state, SnapPosition.Start),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(rounds * count) { index ->
            Box(
                Modifier
                    .height(ROW)
                    .width(80.dp)
                    .graphicsLayer {
                        val away = index - state.firstVisibleItemIndex - state.firstVisibleItemScrollOffset / row
                        val near = 1f - abs(away).coerceAtMost(1.6f) / 1.6f
                        val size = .55f + .45f * near
                        scaleX = size
                        scaleY = size
                        transformOrigin = TransformOrigin(if (lean == Alignment.CenterEnd) 1f else 0f, .5f)
                        alpha = .2f + .8f * near * near
                    }
                    .selectable(false) { scope.launch { state.animateScrollToItem(index) } },
                contentAlignment = lean
            ) { Text(label(index % count), style = clockStyle(56.sp), color = MaterialTheme.colorScheme.onBackground, maxLines = 1, softWrap = false) }
        }
    }
}
