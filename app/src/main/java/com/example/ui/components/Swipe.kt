package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.ui.icons.Icons
import com.example.ui.theme.Settle
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** Swipe either way to delete. The bin grows until it is far enough, then the phone taps back. */
@Composable
fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val offset = remember { Animatable(0f) }
    val width = remember { floatArrayOf(1f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val fling = with(LocalDensity.current) { 900.dp.toPx() }
    fun far(at: Float) = abs(at) > width[0] * .38f

    Box(modifier.onSizeChanged { width[0] = it.width.toFloat() }) {
        val colors = MaterialTheme.colorScheme
        Box(
            Modifier
                .matchParentSize()
                // Only where the row has been pulled away: the row itself lets its ground through.
                .drawWithContent {
                    val at = offset.value
                    if (at != 0f) clipRect(left = if (at > 0f) 0f else size.width + at, right = if (at > 0f) at else size.width) { this@drawWithContent.drawContent() }
                }
                .clip(MaterialTheme.shapes.large)
                .background(colors.error.copy(alpha = .14f))
        ) {
            listOf(AbsoluteAlignment.CenterLeft, AbsoluteAlignment.CenterRight).forEachIndexed { i, side ->
                Icon(
                    Icons.Trash,
                    null,
                    Modifier
                        .align(side)
                        .padding(horizontal = 28.dp)
                        .size(24.dp)
                        .graphicsLayer {
                            val here = if (i == 0) offset.value > 0f else offset.value < 0f
                            val grown = (abs(offset.value) / (width[0] * .38f)).coerceAtMost(1f)
                            alpha = if (here) grown else 0f
                            scaleX = .6f + .4f * grown
                            scaleY = scaleX
                        },
                    tint = colors.error
                )
            }
        }
        Box(
            Modifier
                .graphicsLayer { translationX = offset.value }
                .draggable(
                    rememberDraggableState { delta ->
                        val before = offset.value
                        if (far(before + delta) && !far(before)) {
                            haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                        }
                        scope.launch { offset.snapTo(before + delta) }
                    },
                    Orientation.Horizontal,
                    onDragStopped = { velocity ->
                        val thrown = abs(velocity) > fling && sign(velocity) == sign(offset.value)
                        if (far(offset.value) || thrown) {
                            offset.animateTo(sign(offset.value) * width[0] * 1.1f, tween(220, easing = Settle))
                            onDelete()
                        } else {
                            offset.animateTo(0f, tween(320, easing = Settle))
                        }
                    }
                )
        ) { content() }
    }
}
