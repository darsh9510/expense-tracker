package com.darsh.expensetracker.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec 1.6 check: text stays readable in both modes.
 * Uses the WCAG contrast rule: normal text needs a ratio of at least 4.5 to its background.
 */
class ContrastTest {
    private fun ratio(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (maxOf(la, lb) / minOf(la, lb)).toDouble()
    }

    private fun assertReadable(name: String, text: Color, background: Color) {
        val r = ratio(text, background)
        assertTrue("$name contrast is ${"%.2f".format(r)}, needs 4.5", r >= 4.5)
    }

    @Test fun lightModeTextIsReadable() {
        assertReadable("light text", LightColors.onSurface, LightColors.surface)
        assertReadable("light secondary text", LightColors.onSurfaceVariant, LightColors.surface)
        assertReadable("light button text", LightColors.onPrimary, LightColors.primary)
        assertReadable("light heading", LightColors.primary, LightColors.surface)
    }

    @Test fun darkModeTextIsReadable() {
        assertReadable("dark text", DarkColors.onSurface, DarkColors.surface)
        assertReadable("dark secondary text", DarkColors.onSurfaceVariant, DarkColors.surface)
        assertReadable("dark button text", DarkColors.onPrimary, DarkColors.primary)
        assertReadable("dark heading", DarkColors.primary, DarkColors.surface)
    }

    @Test fun moneyColoursAreReadableInBothModes() {
        assertReadable("light expense", LightMoneyColors.expense, LightColors.surface)
        assertReadable("light income", LightMoneyColors.income, LightColors.surface)
        assertReadable("dark expense", DarkMoneyColors.expense, DarkColors.surface)
        assertReadable("dark income", DarkMoneyColors.income, DarkColors.surface)
        assertReadable("light expense on card", LightMoneyColors.expense, LightColors.surfaceContainer)
        assertReadable("dark expense on card", DarkMoneyColors.expense, DarkColors.surfaceContainer)
    }

    @Test fun expenseIsRedAndIncomeIsGreen() {
        for (m in listOf(LightMoneyColors, DarkMoneyColors)) {
            assertTrue(m.expense.red > m.expense.green)
            assertTrue(m.income.green > m.income.red)
        }
    }

    /** D-31: every colour choice keeps buttons and headings readable in both looks. */
    @Test fun everyAccentIsReadable() {
        for (a in Accent.entries) {
            val dark = darkColors(a)
            val light = lightColors(a)
            assertReadable("${a.label} dark button text", dark.onPrimary, dark.primary)
            assertReadable("${a.label} dark heading", dark.primary, dark.surface)
            assertReadable("${a.label} light button text", light.onPrimary, light.primary)
            assertReadable("${a.label} light heading", light.primary, light.surface)
            for (isDark in listOf(true, false)) {
                val look = lookColors(a, isDark)
                assertReadable("${a.label} hero text", look.onHero, look.heroTop)
                assertReadable("${a.label} hero soft text", look.onHeroSoft, look.heroTop)
            }
        }
    }

    @Test fun unknownAccentIsOcean() {
        assertTrue(Accent.of("nope") == Accent.OCEAN)
        assertTrue(Accent.of("ocean") == Accent.OCEAN)
    }
}
