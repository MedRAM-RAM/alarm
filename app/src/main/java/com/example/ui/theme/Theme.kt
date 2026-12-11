package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FajrDarkColorScheme = darkColorScheme(
    primary = DawnAmber,
    onPrimary = OnDawnAmber,
    primaryContainer = DawnAmberContainer,
    onPrimaryContainer = OnDawnAmberContainer,
    secondary = SkyCyan,
    onSecondary = OnSkyCyan,
    secondaryContainer = SkyCyanContainer,
    onSecondaryContainer = OnSkyCyanContainer,
    tertiary = SunriseCoral,
    onTertiary = OnSunriseCoral,
    tertiaryContainer = SunriseCoralContainer,
    onTertiaryContainer = OnSunriseCoralContainer,
    background = MidnightBackground,
    onBackground = SlateTextPrimary,
    surface = MidnightSurface,
    onSurface = SlateTextPrimary,
    surfaceVariant = MidnightSurfaceVariant,
    onSurfaceVariant = SlateTextSecondary,
    surfaceContainerLow = MidnightSurface,
    surfaceContainer = MidnightSurfaceElevated,
    surfaceContainerHigh = MidnightSurfaceVariant,
    outline = MidnightOutline,
    outlineVariant = MidnightOutlineVariant,
    error = DangerRed,
    onError = Color.White
)

private val FajrLightColorScheme = lightColorScheme(
    primary = AmberDeep,
    onPrimary = Color.White,
    primaryContainer = AmberLightContainer,
    onPrimaryContainer = OnAmberLightContainer,
    secondary = SkyBlueDeep,
    onSecondary = Color.White,
    secondaryContainer = SkyBlueLightContainer,
    onSecondaryContainer = OnSkyBlueLightContainer,
    tertiary = CoralDeep,
    onTertiary = Color.White,
    tertiaryContainer = CoralLightContainer,
    onTertiaryContainer = OnCoralLightContainer,
    background = MorningBackground,
    onBackground = MorningTextPrimary,
    surface = MorningSurface,
    onSurface = MorningTextPrimary,
    surfaceVariant = MorningSurfaceVariant,
    onSurfaceVariant = MorningTextSecondary,
    surfaceContainerLow = MorningSurface,
    surfaceContainer = MorningSurfaceElevated,
    surfaceContainerHigh = MorningSurfaceVariant,
    outline = MorningOutline,
    error = DangerRed,
    onError = Color.White
)

val FajrShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

@Composable
fun FajrAlarmTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FajrDarkColorScheme else FajrLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FajrTypography,
        shapes = FajrShapes,
        content = content
    )
}
