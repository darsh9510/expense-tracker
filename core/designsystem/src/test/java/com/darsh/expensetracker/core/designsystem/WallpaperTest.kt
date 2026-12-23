package com.darsh.expensetracker.core.designsystem

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 17.6: "From your wallpaper" on Android 12 and later; money colours keep their meaning. */
class WallpaperTest {
    @Test fun offeredFromAndroid12() {
        assertFalse(Wallpaper.offered(30))
        assertTrue(Wallpaper.offered(31))
    }

    @Test fun aSavedWallpaperChoiceFallsBackOnOlderPhones() {
        assertTrue(Wallpaper.inUse("wallpaper", 34))
        assertFalse(Wallpaper.inUse("wallpaper", 30))
        assertEquals(Accent.OCEAN, Accent.of("wallpaper"))
        assertFalse(Wallpaper.inUse("mint", 34))
    }

    @Test fun heroTakesTheWallpaperButSpendingKeepsItsColour() {
        val scheme = darkColorScheme(primaryContainer = Color(0xFF123456), onPrimaryContainer = Color(0xFFABCDEF))
        val look = wallpaperLook(scheme, dark = true)
        assertEquals(Color(0xFF123456), look.heroTop)
        assertEquals(Color(0xFFABCDEF), look.onHero)
        assertEquals(DarkLookColors.heroSpend, look.heroSpend)
    }
}
