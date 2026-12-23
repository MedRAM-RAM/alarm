package com.example.ui.components

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.ui.theme.Settle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** One quiet entrance: a short rise and fade, a little later for each [order] down the page. */
@Composable
fun Modifier.appear(order: Int = 0): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(480, delayMillis = order * 45, easing = Settle)) }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 20.dp.toPx()
    }
}

/** What is open above the page, where it grew out of, and how far it has grown. */
@Stable
class RevealState<T : Any>(initial: T?, private val scope: CoroutineScope) {
    var shown by mutableStateOf(initial)
        private set
    var origin by mutableStateOf(Rect.Zero)
        private set
    internal val progress = Animatable(if (initial == null) 0f else 1f)
    internal var closing = false
        private set

    /** 0 closed, 1 covers the page. */
    val amount: Float get() = progress.value

    fun open(value: T, from: Rect) {
        origin = from
        shown = value
        closing = false
        scope.launch { progress.animateTo(1f, tween(480, easing = Settle)) }
    }

    fun close() {
        closing = true
        scope.launch {
            progress.animateTo(0f, tween(360, easing = Settle))
            shown = null
        }
    }

    internal suspend fun drag(amount: Float) {
        if (!closing) progress.snapTo(1f - .12f * amount)
    }

    /** Back to full size after a gesture that did not close it. */
    internal suspend fun settle() {
        if (!closing) progress.animateTo(1f, tween(240, easing = Settle))
    }
}

@Composable
fun <T : Any> rememberReveal(saver: Saver<T, Any>): RevealState<T> {
    val scope = rememberCoroutineScope()
    return rememberSaveable(
        saver = Saver(
            save = { state -> state.shown?.let { with(saver) { save(it) } } },
            restore = { RevealState(saver.restore(it), scope) }
        )
    ) { RevealState(null, scope) }
}

/**
 * Opens a full page out of the thing that was tapped and closes it back into it. The page is laid out
 * once at its full size and only its clip moves, so the motion costs no layout work.
 * [onBack] runs once the back gesture is completed; the page follows the finger until then.
 */
@Composable
fun <T : Any> Reveal(state: RevealState<T>, onBack: () -> Unit, content: @Composable (T) -> Unit) {
    val value = state.shown ?: return
    PredictiveBackHandler { gesture ->
        try {
            gesture.collect { state.drag(it.progress) }
            if (!state.closing) onBack()
            state.settle()
        } catch (cancelled: CancellationException) {
            state.settle()
            throw cancelled
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val open = state.amount
                if (open < 1f) {
                    clip = true
                    shape = Opening(lerp(state.origin, size.toRect(), open), lerp(16.dp.toPx(), 28.dp.toPx(), open))
                    // The tapped element dissolves into the page instead of being covered by it.
                    alpha = (open * 3.2f).coerceAtMost(1f)
                }
            }
    ) { content(value) }
}

private data class Opening(val bounds: Rect, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rounded(RoundRect(bounds, CornerRadius(minOf(radius, bounds.minDimension / 2))))
}
