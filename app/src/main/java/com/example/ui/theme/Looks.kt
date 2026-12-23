package com.example.ui.theme

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.data.local.Look
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The few colours a look is made of; every other one is a step between [ground] and [ink]. The [lights] are never
 * brighter (or, on a light ground, darker) than text on them can bear, so they may drift anywhere: see LookTest.
 * With [turning], they and the ground go through all colours meanwhile.
 */
class Tint(val ground: Color, val ink: Color, val accent: Color, val lights: List<Color>, val turning: Boolean = false) {
    fun applyTo(base: ColorScheme): ColorScheme {
        val dark = ground.luminance() < .5f
        fun step(amount: Float) = lerp(ground, ink, amount)
        val card = when {
            // Smoked glass over lights: it holds them back behind the text instead of adding to them.
            dark && lights.isNotEmpty() -> ground.copy(alpha = .4f)
            dark -> ink.copy(alpha = .08f)
            ground == Color.White -> ink.copy(alpha = .04f)
            else -> Color.White.copy(alpha = .62f)
        }
        val control = ink.copy(alpha = if (dark) .12f else .07f)
        // Sheets, dialogs and menus lie over other things, so they are opaque.
        val sheet = (if (dark) step(.08f) else Color.White).let { plain -> lights.firstOrNull()?.takeIf { !turning }?.let { lerp(plain, it, if (dark) .3f else .12f) } ?: plain }
        val chosenText = if (dark) lerp(ground, Color.Black, .4f) else Color.White
        return base.copy(
            primary = ink, onPrimary = chosenText, primaryContainer = ink, onPrimaryContainer = chosenText,
            secondaryContainer = control, onSecondaryContainer = ink,
            tertiary = accent, onTertiary = chosenText,
            background = ground, onBackground = ink, surface = ground, onSurface = ink,
            onSurfaceVariant = step(if (dark) .86f else .8f), outline = step(if (dark) .76f else .74f), outlineVariant = ink.copy(alpha = .1f),
            surfaceVariant = control, surfaceContainerLow = card, surfaceContainer = card, surfaceContainerHigh = control,
            surfaceContainerHighest = control, surfaceBright = sheet,
            inverseSurface = ink, inverseOnSurface = chosenText, inversePrimary = chosenText,
            error = if (dark) Color(0xFFFF9C93) else Color(0xFFB3201F)
        )
    }
}

private fun dark(ground: Long, accent: Long, vararg lights: Long, turning: Boolean = false) =
    Tint(Color(ground), Color.White, Color(accent), lights.map { Color(it) }, turning)
private fun light(ground: Long, ink: Long, accent: Long, vararg lights: Long, turning: Boolean = false) =
    Tint(Color(ground), Color(ink), Color(accent), lights.map { Color(it) }, turning)

/** Null for the look the app comes with. */
fun Look.tint(dark: Boolean): Tint? = when (this) {
    Look.MONO -> null
    Look.PURE -> if (dark) dark(0xFF000000, 0xFFFF6B3D) else light(0xFFFFFFFF, 0xFF000000, 0xFFC8410F)
    Look.SAND -> if (dark) Tint(Color(0xFF15110C), Color(0xFFF7EEDF), Color(0xFFF0A93C), emptyList())
    else light(0xFFF3EBDD, 0xFF2B2117, 0xFFA8480A)
    Look.DAWN -> if (dark) dark(0xFF0A0D26, 0xFFFFB25E, 0xFF2C3E9C, 0xFF93344F, 0xFF97471F, 0xFF46308A)
    else light(0xFFF5F1F8, 0xFF1C1B2E, 0xFFBE3F0C, 0xFFB9CBFF, 0xFFFFBFCC, 0xFFFFD0A1, 0xFFD6C6FF)
    Look.SUNSET -> if (dark) dark(0xFF1D0A12, 0xFFFFC44D, 0xFF9E3D1B, 0xFF932743, 0xFF6C2C6C, 0xFF7F4F12)
    else light(0xFFFCF1EB, 0xFF2D1518, 0xFFB03210, 0xFFFFBB9E, 0xFFFFB2BC, 0xFFF0C2EC, 0xFFFFDB9A)
    Look.ROSE -> if (dark) dark(0xFF1C0A1A, 0xFFFF86B7, 0xFF962F69, 0xFF8A2E45, 0xFF5E2F8C, 0xFF8B3C50)
    else light(0xFFFCF0F5, 0xFF2D1424, 0xFFB81A5B, 0xFFFFB4D0, 0xFFFFC7C0, 0xFFDFC2FF, 0xFFFFD3E3)
    Look.SEA -> if (dark) dark(0xFF041129, 0xFFFFC15C, 0xFF0B5E92, 0xFF1A44A0, 0xFF0A646C, 0xFF2B3388)
    else light(0xFFECF5FC, 0xFF0C2036, 0xFFB8470C, 0xFFA3D9F7, 0xFFB1C8FF, 0xFFA2E7E3, 0xFFCCE1FF)
    Look.AURORA -> if (dark) dark(0xFF03131A, 0xFF5BE8AE, 0xFF0D6A59, 0xFF1F4F92, 0xFF2A6B36, 0xFF4F3190)
    else light(0xFFEDF8F5, 0xFF0B2624, 0xFF04724F, 0xFFA4E9D3, 0xFFB3D3FF, 0xFFC5EFB0, 0xFFD3C8FF)
    Look.OASIS -> if (dark) dark(0xFF0B140A, 0xFFFFCF5C, 0xFF33682A, 0xFF645F16, 0xFF0F6550, 0xFF4B5A1B)
    else light(0xFFF3F7EA, 0xFF1B2412, 0xFF9A4B06, 0xFFC8EAA5, 0xFFF4E493, 0xFFA9E6C8, 0xFFE2EEA3)
    Look.SPECTRUM -> if (dark) dark(0xFF111031, 0xFFFFD166, 0xFF3245A1, 0xFF7A2776, 0xFF5E3594, 0xFF8B1D4C, turning = true)
    else light(0xFFEFEEFD, 0xFF1A1A24, 0xFFB3260F, 0xFFB7CEFF, 0xFFF7B9F0, 0xFFDBC2FF, 0xFFFFB6CE, turning = true)
}

/** This colour [degrees] further round the colour wheel, and as light to the eye as before. */
internal fun Color.turned(degrees: Float): Color {
    val (lightness, a, b) = convert(ColorSpaces.Oklab)
    val angle = degrees * PI.toFloat() / 180
    return Color(lightness, a * cos(angle) - b * sin(angle), a * sin(angle) + b * cos(angle), 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
}

internal val LocalTint = staticCompositionLocalOf<Tint?> { null }

/** The ground of a page, with the look's lights drifting on it. While it is [covered] they rest. */
@Composable
fun Ground(modifier: Modifier = Modifier, covered: () -> Boolean = { false }, content: @Composable BoxScope.() -> Unit = {}) {
    val tint = LocalTint.current
    val still = MaterialTheme.colorScheme.background
    Box(modifier.drawBehind { drawRect(if (tint?.turning == true) tint.ground.turned(Drift.degrees) else still) }) {
        if (!tint?.lights.isNullOrEmpty()) Lights(tint, covered)
        content()
    }
}

/** Unless it changes colour, each light is drawn once and only its layer moves, so a frame costs next to nothing. */
@Composable
private fun BoxScope.Lights(tint: Tint, covered: () -> Boolean) {
    LaunchedEffect(Unit) { Drift.follow { !covered() } }
    Box(Modifier.matchParentSize().clipToBounds().graphicsLayer { alpha = if (covered()) 0f else 1f }) {
        tint.lights.forEachIndexed { i, light ->
            Spacer(
                Modifier.matchParentSize().graphicsLayer {
                    val phase = i / tint.lights.size.toFloat()
                    translationX = size.width * .46f * Drift.wave(5 + i, phase)
                    translationY = size.height * .4f * Drift.wave(7 - i, phase + .2f)
                    scaleX = 1f + .2f * Drift.wave(9 - 2 * i, phase)
                    scaleY = scaleX
                }.drawBehind {
                    val color = if (tint.turning) light.turned(Drift.degrees) else light
                    val radius = size.maxDimension * .52f
                    // Falls off like a blurred spot, without an edge.
                    val soft = Brush.radialGradient(
                        0f to color, .3f to color.copy(alpha = .8f), .6f to color.copy(alpha = .33f), .82f to color.copy(alpha = .08f), 1f to color.copy(alpha = 0f),
                        center = center, radius = radius
                    )
                    drawCircle(soft, radius)
                }
            )
        }
    }
}

/** The one clock of all lights, so a page that opens over another goes on from the same picture. */
private object Drift {
    private const val CYCLE_MILLIS = 150_000f
    private const val START = .1f
    private var turn by mutableFloatStateOf(START)
    private var last = 0L

    /** How far the changing colours have gone round the wheel. They take a third of the cycle for all of them. */
    val degrees get() = 3 * 360 * (turn - START)

    fun wave(speed: Int, phase: Float) = sin(2 * PI.toFloat() * (speed * turn + phase))

    suspend fun follow(visible: () -> Boolean) {
        val motion = currentCoroutineContext()[MotionDurationScale]
        snapshotFlow { visible() && motion?.scaleFactor != 0f }.collectLatest { moving ->
            while (moving) {
                withInfiniteAnimationFrameMillis { now ->
                    // Several grounds may add to it, and after a pause it goes on where it stopped.
                    turn = (turn + (now - last).coerceIn(0L, 64L) / CYCLE_MILLIS) % 1f
                    last = now
                }
                // They move slowly: half the frames look the same and spare the battery.
                delay(24)
            }
        }
    }
}
