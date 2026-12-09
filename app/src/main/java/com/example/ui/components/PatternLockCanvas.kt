package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.alarm.AlarmChallengeGenerator
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessMint
import kotlin.math.hypot

@Composable
fun PatternLockCanvas(
    modifier: Modifier = Modifier,
    targetPattern: List<Int> = emptyList(),
    showTargetHint: Boolean = true,
    interactive: Boolean = true,
    isErrorState: Boolean = false,
    isSuccessState: Boolean = false,
    onPatternCompleted: (List<Int>) -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val selectedNodes = remember(targetPattern, isErrorState) { mutableStateListOf<Int>() }
    var currentDragOffset by remember { mutableStateOf<Offset?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val surfaceDotColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    val activeLineColor = when {
        isSuccessState -> SuccessMint
        isErrorState -> DangerRed
        else -> primaryColor
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics { contentDescription = "شبكة رسم النمط" }
            .then(
                if (interactive) {
                    Modifier.pointerInput(targetPattern) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                selectedNodes.clear()
                                currentDragOffset = startOffset
                                val hit = findHitNode(startOffset, size.width.toFloat(), size.height.toFloat())
                                if (hit != null) {
                                    selectedNodes.add(hit)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val pos = change.position
                                currentDragOffset = pos
                                val hit = findHitNode(pos, size.width.toFloat(), size.height.toFloat())
                                if (hit != null && hit !in selectedNodes) {
                                    val last = selectedNodes.lastOrNull()
                                    if (last != null) {
                                        val mid = AlarmChallengeGenerator.middleNodeIfAny(last, hit)
                                        if (mid != null && mid !in selectedNodes) {
                                            selectedNodes.add(mid)
                                        }
                                    }
                                    selectedNodes.add(hit)
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            },
                            onDragEnd = {
                                currentDragOffset = null
                                if (selectedNodes.isNotEmpty()) {
                                    val result = selectedNodes.toList()
                                    onPatternCompleted(result)
                                }
                            },
                            onDragCancel = {
                                currentDragOffset = null
                                selectedNodes.clear()
                            }
                        )
                    }
                } else {
                    Modifier
                }
            )
    ) {
        val centers = computeNodeCenters(size.width, size.height)
        val dotRadius = size.minDimension * 0.045f
        val outerRingRadius = size.minDimension * 0.095f

        // Draw faint target hint guide if enabled
        if (showTargetHint && targetPattern.size >= 2) {
            for (i in 0 until targetPattern.lastIndex) {
                val start = centers[targetPattern[i]]
                val end = centers[targetPattern[i + 1]]
                drawLine(
                    color = secondaryColor.copy(alpha = 0.28f),
                    start = start,
                    end = end,
                    strokeWidth = size.minDimension * 0.022f,
                    cap = StrokeCap.Round
                )
            }
            // Mark start node of hint
            val firstCenter = centers[targetPattern.first()]
            drawCircle(
                color = secondaryColor.copy(alpha = 0.4f),
                radius = outerRingRadius * 1.15f,
                center = firstCenter
            )
        }

        // Draw active user drawn lines
        if (selectedNodes.size >= 2) {
            for (i in 0 until selectedNodes.lastIndex) {
                val start = centers[selectedNodes[i]]
                val end = centers[selectedNodes[i + 1]]
                drawLine(
                    color = activeLineColor,
                    start = start,
                    end = end,
                    strokeWidth = size.minDimension * 0.032f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Draw trailing line to finger
        val dragPos = currentDragOffset
        val lastNode = selectedNodes.lastOrNull()
        if (dragPos != null && lastNode != null) {
            drawLine(
                color = activeLineColor.copy(alpha = 0.7f),
                start = centers[lastNode],
                end = dragPos,
                strokeWidth = size.minDimension * 0.026f,
                cap = StrokeCap.Round
            )
        }

        // Draw 9 nodes
        centers.forEachIndexed { index, center ->
            val isSelected = index in selectedNodes
            val isTargetStart = showTargetHint && targetPattern.firstOrNull() == index
            val isInTarget = showTargetHint && index in targetPattern

            if (isSelected) {
                drawCircle(
                    color = activeLineColor.copy(alpha = 0.22f),
                    radius = outerRingRadius,
                    center = center
                )
            } else if (isInTarget) {
                drawCircle(
                    color = secondaryColor.copy(alpha = if (isTargetStart) 0.25f else 0.12f),
                    radius = outerRingRadius * 0.85f,
                    center = center
                )
            }

            val nodeColor: Color = when {
                isSelected -> activeLineColor
                isTargetStart -> secondaryColor
                isInTarget -> secondaryColor.copy(alpha = 0.7f)
                else -> surfaceDotColor
            }

            drawCircle(
                color = nodeColor,
                radius = if (isSelected) dotRadius * 1.25f else dotRadius,
                center = center
            )
        }
    }
}

private fun computeNodeCenters(width: Float, height: Float): List<Offset> {
    val paddingX = width * 0.18f
    val paddingY = height * 0.18f
    val stepX = (width - paddingX * 2) / 2f
    val stepY = (height - paddingY * 2) / 2f
    return (0..8).map { index ->
        val row = index / 3
        val col = index % 3
        Offset(
            x = paddingX + col * stepX,
            y = paddingY + row * stepY
        )
    }
}

private fun findHitNode(point: Offset, width: Float, height: Float): Int? {
    val centers = computeNodeCenters(width, height)
    val hitRadius = minOf(width, height) * 0.14f
    centers.forEachIndexed { idx, center ->
        if (hypot(point.x - center.x, point.y - center.y) <= hitRadius) {
            return idx
        }
    }
    return null
}
