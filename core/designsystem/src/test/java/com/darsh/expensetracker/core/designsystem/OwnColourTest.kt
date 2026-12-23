package com.darsh.expensetracker.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 20.1: whatever colour you make, buttons, headings and the hero card stay readable in dark and light. */
class OwnColourTest {
    private fun ratio(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb) / minOf(la, lb)
    }

    private fun readable(name: String, text: Color, background: Color) {
        val r = ratio(text, background)
        assertTrue("$name contrast is ${"%.2f".format(r)}, needs 4.5", r >= 4.5)
    }

    @Test fun everyColourYouCanMakeIsReadable() {
        for (hue in 0 until 360 step 10) for (strength in listOf(0, 25, 50, 75, 100)) {
            val c = OwnColour.colors(OwnColour.Pick(hue, strength))
            val name = "hue $hue strength $strength"
            val dark = darkColors(c)
            val light = lightColors(c)
            readable("$name dark button", dark.onPrimary, dark.primary)
            readable("$name dark heading", dark.primary, dark.surface)
            readable("$name light button", light.onPrimary, light.primary)
            readable("$name light heading", light.primary, light.surface)
            for (isDark in listOf(true, false)) {
                val look = lookColors(c, isDark)
                readable("$name hero text", look.onHero, look.heroTop)
                readable("$name hero soft text", look.onHeroSoft, look.heroTop)
            }
        }
    }

    @Test fun savedChoiceIsReadBack() {
        assertEquals(OwnColour.Pick(210, 70), OwnColour.decode(OwnColour.Pick(210, 70).encode()))
        assertEquals(OwnColour.decode(OwnColour.DEFAULT), OwnColour.decode("nonsense"))
        assertEquals(OwnColour.Pick(10, 100), OwnColour.decode("370,150"))
    }

    @Test fun readyMadeColoursStayTheSame() {
        assertEquals(Accent.MINT.colors, OwnColour.forChoice("mint", "200,70"))
        assertEquals(OwnColour.colors(OwnColour.Pick(30, 40)), OwnColour.forChoice(OwnColour.KEY, "30,40"))
    }
}
