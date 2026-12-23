package com.example

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.example.data.local.Look
import com.example.ui.theme.tint
import com.example.ui.theme.turned
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LookTest {
    private fun contrast(a: Color, b: Color): Float {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + .05f) / (dark + .05f)
    }

    /** Text stays readable wherever the lights drift: a mix of lights is never worse than the worst of them. */
    @Test fun textIsReadableOnEveryLook() {
        val poor = mutableListOf<String>()
        for (look in Look.entries) for (dark in listOf(true, false)) {
            val tint = look.tint(dark) ?: continue
            val colors = tint.applyTo(if (dark) darkColorScheme() else lightColorScheme())
            fun check(what: String, ink: Color, ground: Color, least: Float) {
                val seen = contrast(ink.compositeOver(ground), ground)
                if (seen < least) poor += "$look dark=$dark $what %.2f < $least".format(seen)
            }
            val still = listOf(tint.ground) + tint.lights
            // Those that change colour are looked at all the way round.
            val lights = if (tint.turning) (0..359).flatMap { degrees -> still.map { it.turned(degrees.toFloat()) } } else still
            for ((i, light) in lights.withIndex()) {
                val card = colors.surfaceContainer.compositeOver(light)
                for ((name, ground) in listOf("page" to light, "card" to card, "control" to colors.surfaceContainerHigh.compositeOver(card))) {
                    check("text on $name, light $i", colors.onSurface, ground, 6f)
                    check("quiet text on $name, light $i", colors.onSurfaceVariant, ground, 4.5f)
                    check("the hand on $name, light $i", colors.tertiary, ground, 3f)
                }
                check("hint on card, light $i", colors.outline, card, 4.5f)
                check("tab icon, light $i", colors.outline, light, 3f)
                check("error on card, light $i", colors.error, card, 3f)
            }
            check("text on sheet", colors.onSurface, colors.surfaceBright, 7f)
            check("quiet text on sheet", colors.onSurfaceVariant, colors.surfaceBright, 4.5f)
            check("hint on sheet", colors.outline, colors.surfaceBright, 4.5f)
            check("error on sheet", colors.error, colors.surfaceBright, 4.5f)
            check("text on a plate", colors.onPrimary, colors.primary, 7f)
        }
        assertTrue(poor.take(40).joinToString("\n", "\n"), poor.isEmpty())
    }

    @Test fun changingLightsGoThroughAllColoursWithoutAJump() {
        for (dark in listOf(true, false)) for (light in Look.SPECTRUM.tint(dark)!!.lights) {
            val round = (0..360).map { light.turned(it.toFloat()) }
            fun strongest(color: Color) = listOf("red" to color.red, "green" to color.green, "blue" to color.blue).sortedByDescending { it.second }.map { it.first }
            assertEquals("Every order of red, green and blue: all six sectors of the wheel", 6, round.map(::strongest).toSet().size)
            for ((a, b) in round.zipWithNext()) {
                val step = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
                assertTrue("$a to $b", step < .06f)
            }
            assertEquals(round.first(), round.last())
        }
    }
}
