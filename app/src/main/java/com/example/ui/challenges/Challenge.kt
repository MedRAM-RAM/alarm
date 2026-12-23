package com.example.ui.challenges

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.PatternMode
import com.example.ui.components.tap
import com.example.ui.icons.Icons
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle

/**
 * The proof of being awake. [onProgress] goes from 0 to 1 as it is solved, [onSolved] is called once and
 * ends the alarm.
 */
@Composable
fun Challenge(alarm: AlarmEntity, wordLanguage: String, onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    when (alarm.getDismissMethodEnum()) {
        DismissMethod.WORD -> WordChallenge(alarm.getWordDifficultyEnum(), wordLanguage, onProgress, onSolved)
        DismissMethod.MATH -> MathChallenge(onProgress, onSolved)
        DismissMethod.PATTERN -> PatternChallenge(
            alarm.getCustomPatternList().takeIf { alarm.getPatternModeEnum() == PatternMode.CUSTOM_PATTERN && it.size >= 4 },
            onProgress, onSolved
        )
        DismissMethod.STARS -> StarsChallenge(onProgress, onSolved)
        DismissMethod.PAIRS -> PairsChallenge(onProgress, onSolved)
        DismissMethod.DIGITS -> DigitsChallenge(onProgress, onSolved)
        DismissMethod.SHAPES -> ShapesChallenge(onProgress, onSolved)
        DismissMethod.SHAKE -> ShakeChallenge(onProgress, onSolved)
        DismissMethod.TAP -> TapChallenge(onProgress, onSolved)
        DismissMethod.SLIDE -> SlideChallenge(onProgress, onSolved)
    }
}

/** True where the whole challenge has to fit a small phone, or one lying on its side. */
internal val LocalTight = compositionLocalOf { false }

/** The one line that says what to do now, read aloud when it changes. */
@Composable
internal fun Instruction(text: String, wrong: Boolean = false) = Text(
    text,
    Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    style = MaterialTheme.typography.titleMedium,
    color = if (wrong) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    textAlign = TextAlign.Center
)

/** A brief sideways shake, with a matching tap from the phone, each time [mistakes] goes up. */
@Composable
internal fun Modifier.nudge(mistakes: Int): Modifier {
    val x = remember { Animatable(0f) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(mistakes) {
        if (mistakes == 0) return@LaunchedEffect
        haptics.performHapticFeedback(HapticFeedbackType.Reject)
        x.animateTo(0f, keyframes { durationMillis = 380; -1f at 50; 1f at 130; -.6f at 220; .3f at 300 })
    }
    return graphicsLayer { translationX = x.value * 12.dp.toPx() }
}

/** Entry places that fill from the left, the way the code above them is read. */
@Composable
internal fun Slots(count: Int, filled: Int, modifier: Modifier = Modifier, content: @Composable (Int) -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier, Arrangement.spacedBy(10.dp)) {
            repeat(count) { i ->
                val on by animateFloatAsState(if (i < filled) 1f else 0f, tween(200, easing = Settle), label = "slot")
                Box(
                    Modifier
                        .size(if (LocalTight.current) DpSize(40.dp, 48.dp) else DpSize(52.dp, 60.dp))
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .graphicsLayer {
                            alpha = on
                            scaleX = .7f + .3f * on
                            scaleY = scaleX
                        },
                    contentAlignment = Alignment.Center
                ) { if (i < filled) content(i) }
            }
        }
    }

/** A number pad in the order every phone has it, whatever the direction of the page. */
@Composable
internal fun Keypad(onDigit: (Int) -> Unit, onErase: () -> Unit) =
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.widthIn(max = 320.dp), Arrangement.spacedBy(8.dp)) {
            listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9), listOf(null, 0, -1)).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { key ->
                        when (key) {
                            null -> Spacer(Modifier.weight(1f))
                            -1 -> Key(Modifier.weight(1f), "مسح", onErase) {
                                Icon(Icons.Backspace, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            else -> Key(Modifier.weight(1f), key.toString(), { onDigit(key) }) {
                                Text(key.toString(), style = clockStyle(26.sp), color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }
    }

@Composable
internal fun Key(modifier: Modifier, description: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier
            .height(if (LocalTight.current) 44.dp else 56.dp)
            .tap(MaterialTheme.shapes.medium) { haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap); onClick() }
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { content() }
}
