package com.syes.mcal3.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards accessibility: every text/background pair must reach WCAG AA (4.5:1). */
class PaletteContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance().toDouble(), b.luminance().toDouble()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun check(name: String, p: CalcPalette) {
        val pairs = mapOf(
            "digits on number key" to (p.onSurface to p.surface),
            "function key" to (p.onFunction to p.function),
            "operator key" to (p.onOperator to p.operator),
            "equals key" to (p.onAccent to p.accent),
            "secondary text on background" to (p.onSurfaceVariant to p.background),
            "secondary text on surface" to (p.onSurfaceVariant to p.surface),
            "text on background" to (p.onSurface to p.background),
            "error on background" to (p.error to p.background),
            "accent text on surface" to (p.accent to p.surface),
        )
        pairs.forEach { (what, colors) ->
            val ratio = contrast(colors.first, colors.second)
            assertTrue("$name: $what is ${"%.2f".format(ratio)}:1", ratio >= 4.5)
        }
    }

    @Test fun darkPalettesMeetAA() = DarkPalettes.forEachIndexed { i, p -> check("dark #${i + 1}", p) }

    @Test fun lightPalettesMeetAA() = LightPalettes.forEachIndexed { i, p -> check("light #${i + 1}", p) }

    @Test fun threeCalculatorsInEachMode() {
        assertTrue(DarkPalettes.size == 3 && LightPalettes.size == 3)
        assertTrue("accents must differ", DarkPalettes.map { it.accent }.toSet().size == 3)
        assertTrue("accents must differ", LightPalettes.map { it.accent }.toSet().size == 3)
    }
}
