package com.example.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Touch feedback for the whole app, in place of a ripple: a button gives slightly under the finger, and a [row]
 * in a list lights up. Both show a ring on keyboard focus.
 */
data class Give(val shape: Shape, val ink: Color, val row: Boolean = false) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = GiveNode(interactionSource, this)
}

private class GiveNode(private val source: InteractionSource, private val give: Give) : Modifier.Node(), DrawModifierNode {
    private val pressed = Animatable(0f)
    private var focused = false

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collectLatest {
                when (it) {
                    is PressInteraction.Press -> pressed.animateTo(1f, tween(90))
                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        // A quick tap still gets its full dip.
                        pressed.animateTo(1f, tween(60))
                        pressed.animateTo(0f, tween(260, easing = Settle))
                    }
                    is FocusInteraction.Focus -> { focused = true; invalidateDraw() }
                    is FocusInteraction.Unfocus -> { focused = false; invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val outline = give.shape.createOutline(size, layoutDirection, this)
        if (give.row) {
            if (pressed.value > 0f) drawOutline(outline, give.ink, alpha = .1f * pressed.value)
            drawContent()
        } else {
            // The same few pixels on a small button and on a wide one.
            val dip = (6.dp.toPx() / size.maxDimension.coerceAtLeast(1f)).coerceAtMost(.06f)
            scale(1f - dip * pressed.value) { this@draw.drawContent() }
        }
        if (focused) drawOutline(outline, give.ink, style = Stroke(2.dp.toPx()))
    }
}
