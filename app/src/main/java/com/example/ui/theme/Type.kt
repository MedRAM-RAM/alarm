package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

/** IBM Plex Sans Arabic, cut down by tools/make_fonts.py. */
private val Letters = FontFamily(
    Font(R.font.fajr_regular, FontWeight.Normal),
    Font(R.font.fajr_medium, FontWeight.Medium),
    Font(R.font.fajr_semibold, FontWeight.SemiBold)
)

/** Inter, cut by the same script to digits of one width and the signs around them, so a ticking clock never shifts. */
private val Digits = FontFamily(
    Font(R.font.clock_light, FontWeight.Light),
    Font(R.font.clock_semibold, FontWeight.SemiBold)
)

fun clockStyle(size: TextUnit, weight: FontWeight = FontWeight.SemiBold) = TextStyle(
    fontFamily = Digits,
    fontWeight = weight,
    fontSize = size,
    lineHeight = size * 1.1f,
    letterSpacing = if (size.value >= 28f) (-.03f).em else 0.em,
    // On a page that runs from the right, 54 - 47 would otherwise read 47 - 54.
    textDirection = TextDirection.Ltr,
    platformStyle = PlatformTextStyle(includeFontPadding = false)
)

// Letters join in Arabic, so letter spacing stays at zero everywhere.
private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = Letters,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = 0.sp,
    // Balanced lines: no single word is left over on the last one.
    lineBreak = LineBreak.Heading
)

val FajrTypography = Typography(
    displayLarge = text(44, 60, FontWeight.SemiBold),
    displayMedium = text(36, 50, FontWeight.SemiBold),
    displaySmall = text(30, 44, FontWeight.SemiBold),
    headlineLarge = text(30, 44, FontWeight.SemiBold),
    headlineMedium = text(26, 38, FontWeight.SemiBold),
    headlineSmall = text(22, 34, FontWeight.SemiBold),
    titleLarge = text(19, 30, FontWeight.SemiBold),
    titleMedium = text(17, 28, FontWeight.Medium),
    titleSmall = text(15, 24, FontWeight.SemiBold),
    bodyLarge = text(16, 26),
    bodyMedium = text(15, 24),
    bodySmall = text(13, 20),
    labelLarge = text(16, 24, FontWeight.SemiBold),
    labelMedium = text(14, 22, FontWeight.Medium),
    labelSmall = text(13, 20)
)
