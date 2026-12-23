package com.example.ui.challenges

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.QuietButton
import com.example.ui.components.tap
import com.example.ui.icons.Icons
import com.example.ui.theme.Settle
import com.example.ui.theme.clockStyle
import com.example.ui.theme.hand
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Three stars show for a moment among nine places, then have to be found again. */
@Composable
internal fun StarsChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var stars by rememberSaveable { mutableStateOf(ArrayList((0..8).shuffled().take(3))) }
    var found by rememberSaveable { mutableStateOf(ArrayList<Int>()) }
    var showing by rememberSaveable { mutableStateOf(true) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var mistakes by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(round) {
        if (showing) {
            delay(2_700)
            showing = false
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction(
            when {
                showing && mistakes > 0 -> "احفظ المواقع الجديدة"
                showing -> "احفظ مواقع النجوم"
                else -> "أين كانت النجوم؟"
            }
        )
        Spacer(Modifier.height(16.dp))
        Column(Modifier.nudge(mistakes).widthIn(max = 264.dp), Arrangement.spacedBy(10.dp)) {
            repeat(3) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) { column ->
                        val i = row * 3 + column
                        val lit = i in found || (showing && i in stars)
                        val glow by animateFloatAsState(if (lit) 1f else 0f, tween(320, easing = Settle), label = "star")
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .tap(MaterialTheme.shapes.medium, enabled = !showing && !lit) {
                                    if (i in stars) {
                                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                        found = ArrayList(found + i)
                                        onProgress(found.size / 3f)
                                        if (found.size == 3) onSolved()
                                    } else {
                                        mistakes++
                                        found = ArrayList()
                                        onProgress(0f)
                                        stars = ArrayList((0..8).shuffled().take(3))
                                        showing = true
                                        round++
                                    }
                                }
                                .background(colors.surfaceContainerHigh)
                                .semantics { contentDescription = "الخانة ${i + 1}" + if (lit) "، نجمة" else "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Glyph(
                                Shape.STAR, colors.onSurface,
                                Modifier.size(40.dp).graphicsLayer {
                                    alpha = glow
                                    scaleX = .4f + .6f * glow
                                    scaleY = scaleX
                                    rotationZ = -40f * (1f - glow)
                                }
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        QuietButton("أرني النجوم مجدداً", { showing = true; round++ }, icon = Icons.Eye, enabled = !showing)
    }
}

/** Six cards, three pairs. */
@Composable
internal fun PairsChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val cards = rememberSaveable { ArrayList((0..5).shuffled().map { it / 2 }) }
    var matched by rememberSaveable { mutableStateOf(ArrayList<Int>()) }
    var open by remember { mutableStateOf(emptyList<Int>()) }

    LaunchedEffect(open) {
        if (open.size < 2) return@LaunchedEffect
        if (cards[open[0]] == cards[open[1]]) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            matched = ArrayList(matched + open)
            open = emptyList()
            onProgress(matched.size / 6f)
            if (matched.size == 6) {
                delay(350)
                onSolved()
            }
        } else {
            delay(850)
            open = emptyList()
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction("اقلب البطاقات وطابق الأزواج")
        Spacer(Modifier.height(16.dp))
        Column(Modifier.widthIn(max = 288.dp), Arrangement.spacedBy(10.dp)) {
            repeat(2) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(3) { column ->
                        val i = row * 3 + column
                        val up = i in open || i in matched
                        val turn by animateFloatAsState(if (up) 180f else 0f, tween(420, easing = Settle), label = "turn")
                        val face by animateColorAsState(
                            if (i in matched) colors.primary else colors.surfaceContainerHighest, tween(300), label = "face"
                        )
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(.86f)
                                .graphicsLayer {
                                    rotationY = turn
                                    cameraDistance = 12f * density
                                }
                                .tap(MaterialTheme.shapes.medium, enabled = !up && open.size < 2) { open = open + i }
                                .background(if (turn > 90f) face else colors.surfaceContainerHigh)
                                .semantics { contentDescription = if (up) Shape.entries[cards[i]].titleAr else "بطاقة ${i + 1}" },
                            contentAlignment = Alignment.Center
                        ) {
                            if (turn > 90f) {
                                Glyph(
                                    Shape.entries[cards[i]], if (i in matched) colors.onPrimary else colors.onSurface,
                                    Modifier.size(44.dp).graphicsLayer { rotationY = 180f }
                                )
                            } else {
                                // The backs carry the app's letter, the way playing cards do.
                                Text("ف", style = MaterialTheme.typography.headlineSmall, color = colors.outline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DigitsChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val code = rememberSaveable { ArrayList(List(4) { Random.nextInt(10) }) }
    Sequence(code, "أدخل الرمز من اليسار إلى اليمين", onProgress, onSolved,
        symbol = { digit, color -> Text(digit.toString(), style = clockStyle(36.sp), color = color) },
        keys = { press -> Keypad(press) {} }
    )
}

@Composable
internal fun ShapesChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val code = rememberSaveable { ArrayList(List(4) { Random.nextInt(4) }) }
    Sequence(code, "اضغط الأشكال بترتيبها من اليسار", onProgress, onSolved,
        symbol = { shape, color -> Glyph(Shape.entries[shape], color, Modifier.size(34.dp)) },
        keys = { press ->
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.widthIn(max = 340.dp), Arrangement.spacedBy(10.dp)) {
                    Shape.entries.take(4).forEach { shape ->
                        Key(Modifier.weight(1f).height(76.dp), shape.titleAr, { press(shape.ordinal) }) {
                            Glyph(shape, MaterialTheme.colorScheme.onSurface, Modifier.size(34.dp))
                        }
                    }
                }
            }
        }
    )
}

/** Four symbols to repeat in order; one wrong press starts over. */
@Composable
private fun Sequence(
    code: List<Int>,
    instruction: String,
    onProgress: (Float) -> Unit,
    onSolved: () -> Unit,
    symbol: @Composable (Int, Color) -> Unit,
    keys: @Composable (press: (Int) -> Unit) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var entered by rememberSaveable { mutableIntStateOf(0) }
    var mistakes by rememberSaveable { mutableIntStateOf(0) }
    val justFailed = mistakes > 0 && entered == 0
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction(if (justFailed) "ابدأ من جديد من اليسار" else instruction, justFailed)
        Spacer(Modifier.height(16.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            // The accent stands under the symbol whose turn it is.
            val at by animateFloatAsState(entered.coerceAtMost(3).toFloat(), tween(240, easing = Settle), label = "turn")
            Row(
                Modifier.nudge(mistakes).drawBehind {
                    val middle = 28.dp.toPx() + 68.dp.toPx() * at
                    val y = size.height + 6.dp.toPx()
                    drawLine(colors.hand, Offset(middle - 10.dp.toPx(), y), Offset(middle + 10.dp.toPx(), y), 4.dp.toPx(), StrokeCap.Round)
                },
                Arrangement.spacedBy(12.dp)
            ) {
                code.forEachIndexed { i, value ->
                    val color by animateColorAsState(if (i <= entered) colors.onSurface else colors.outline, tween(180), label = "symbol")
                    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) { symbol(value, color) }
                }
            }
        }
        Spacer(Modifier.height(if (LocalTight.current) 20.dp else 28.dp))
        keys { press ->
            // Still in reach for a moment while the solved screen fades in.
            if (entered == code.size) return@keys
            if (press == code[entered]) {
                entered++
                onProgress(entered / 4f)
                if (entered == code.size) onSolved()
            } else {
                entered = 0
                mistakes++
                onProgress(0f)
            }
        }
    }
}

internal enum class Shape(val titleAr: String) {
    CIRCLE("دائرة"), TRIANGLE("مثلث"), DIAMOND("معيّن"), STAR("نجمة")
}

@Composable
internal fun Glyph(shape: Shape, color: Color, modifier: Modifier) = Canvas(modifier) {
    val r = size.minDimension / 2
    if (shape == Shape.CIRCLE) {
        drawCircle(color, r * .88f)
        return@Canvas
    }
    fun at(turn: Float, reach: Float): Offset {
        val angle = (turn - .25f) * 2 * PI.toFloat()
        return center + Offset(cos(angle), sin(angle)) * (r * reach)
    }
    val points = when (shape) {
        Shape.TRIANGLE -> List(3) { at(it / 3f, 1.02f) + Offset(0f, r * .14f) }
        Shape.DIAMOND -> List(4) { at(it / 4f, 1f) }
        else -> List(10) { at(it / 10f, if (it % 2 == 0) 1f else .46f) }
    }
    val outline = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    drawIntoRounded(outline, color, r * .18f)
}

/** Soft corners, matching the rest of the interface. */
private fun DrawScope.drawIntoRounded(path: Path, color: Color, radius: Float) {
    drawContext.canvas.drawPath(
        path,
        Paint().also {
            it.color = color
            it.pathEffect = PathEffect.cornerPathEffect(radius)
        }
    )
}
