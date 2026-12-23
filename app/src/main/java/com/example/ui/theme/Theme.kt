package com.example.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.local.ClockFace
import com.example.data.local.Look
import com.example.data.local.ThemeMode

// Monochrome first: what can be pressed or is chosen is a solid plate in the text colour. `surfaceContainer` is
// a card, `surfaceContainerHigh` a control, `outline` the quietest text and `outlineVariant` a hairline.
private val Ink = Color(0xFF111113)

private val DarkScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Ink,
    primaryContainer = Color.White,
    onPrimaryContainer = Ink,
    secondaryContainer = Color(0xFF1C1C20),
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFFFF6B3D),
    onTertiary = Ink,
    background = Color(0xFF09090B),
    onBackground = Color.White,
    surface = Color(0xFF09090B),
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceVariant = Color(0xFF1C1C20),
    surfaceContainerLow = Color(0xFF141417),
    surfaceContainer = Color(0xFF141417),
    surfaceContainerHigh = Color(0xFF1C1C20),
    surfaceContainerHighest = Color(0xFF2A2A30),
    surfaceBright = Color(0xFF1C1C20),
    surfaceTint = Color.Transparent,
    inverseSurface = Color.White,
    inverseOnSurface = Ink,
    inversePrimary = Ink,
    outline = Color(0xFF8A8A94),
    outlineVariant = Color(0x14FFFFFF),
    error = Color(0xFFF87171),
    onError = Ink
)

private val LightScheme = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Ink,
    onPrimaryContainer = Color.White,
    secondaryContainer = Color(0xFFECECEF),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFC8410F),
    onTertiary = Color.White,
    background = Color(0xFFF6F6F7),
    onBackground = Ink,
    surface = Color(0xFFF6F6F7),
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF55555F),
    surfaceVariant = Color(0xFFECECEF),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFECECEF),
    surfaceContainerHighest = Color(0xFFD9D9DF),
    surfaceBright = Color.White,
    surfaceTint = Color.Transparent,
    inverseSurface = Ink,
    inverseOnSurface = Color.White,
    inversePrimary = Color.White,
    outline = Color(0xFF666671),
    outlineVariant = Color(0x14000000),
    error = Color(0xFFC62828),
    onError = Color.White
)

/** All colours of a look, for the pages and for the widgets. */
fun Look.colors(dark: Boolean): ColorScheme = (if (dark) DarkScheme else LightScheme).let { tint(dark)?.applyTo(it) ?: it }

/** The one accent, kept for small marks: the hand of the alarm on every dial and ruler. */
val ColorScheme.hand: Color get() = tertiary

/** A tick that is not lit. */
val ColorScheme.unlit: Color get() = onBackground.copy(alpha = if (isDark) .17f else .2f)

val ColorScheme.positive: Color get() = if (isDark) Color(0xFF34D399) else Color(0xFF15803D)

val ColorScheme.isDark: Boolean get() = background.luminance() < .5f

/** Chips 8, buttons and rows 12, cards 16, sheets and dialogs 20. */
private val FajrShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

/** The one easing curve: quick to answer, slow to settle. */
val Settle = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** What lies above the page, a sheet or a dialog, is one step lighter, and so are the controls on it. */
@Composable
fun Raised(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    MaterialTheme(
        colors.copy(
            surfaceContainer = colors.surfaceBright,
            surfaceContainerHigh = if (colors.isDark) colors.surfaceContainerHighest else colors.surfaceContainerHigh
        ),
        content = content
    )
}

/** The face every dial is drawn with. */
val LocalClockFace = staticCompositionLocalOf { ClockFace.TICKS }

/** The interface is Arabic only, so it is right-to-left whatever the phone's language is. */
@Composable
fun FajrAlarmTheme(
    darkTheme: Boolean,
    look: Look = Look.MONO,
    face: ClockFace = LocalClockFace.current,
    content: @Composable () -> Unit
) {
    val tint = remember(look, darkTheme) { look.tint(darkTheme) }
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalClockFace provides face,
        LocalTint provides tint
    ) {
        MaterialTheme(
            colorScheme = remember(look, darkTheme) { look.colors(darkTheme) },
            typography = FajrTypography,
            shapes = FajrShapes
        ) {
            CompositionLocalProvider(
                LocalIndication provides Give(FajrShapes.medium, MaterialTheme.colorScheme.primary),
                content = content
            )
        }
    }
}
