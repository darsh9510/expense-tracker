package com.darsh.expensetracker.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 9.6b: the time wheels turn 12-hour picks into the 24-hour time saved on an entry, and back. */
class WheelTimeTest {
    @Test fun midnightAndNoon() {
        assertEquals(12 to false, WheelTime.to12(0))
        assertEquals(12 to true, WheelTime.to12(12))
        assertEquals(0, WheelTime.to24(12, pm = false))
        assertEquals(12, WheelTime.to24(12, pm = true))
    }

    @Test fun everyHourGoesRoundTrip() {
        for (h in 0..23) {
            val (twelve, pm) = WheelTime.to12(h)
            assertTrue(twelve in 1..12)
            assertEquals(h, WheelTime.to24(twelve, pm))
        }
        assertEquals(9 to true, WheelTime.to12(21))
        assertEquals(1 to false, WheelTime.to12(1))
    }

    @Test fun wheelsWrapAround() {
        assertEquals(0, WheelTime.wrap(60 * 100, 60))
        assertEquals(59, WheelTime.wrap(-1, 60))
        assertEquals(5, WheelTime.wrap(12 * 7 + 5, 12))
        assertEquals(60, WheelTime.minutes.size)
        assertEquals("05", WheelTime.minutes[5])
        assertFalse(WheelTime.hours.contains("0"))
        assertEquals(24, WheelTime.hours24.size)
        assertEquals("00", WheelTime.hours24.first())
        assertEquals("23", WheelTime.hours24.last())
    }

    @Test fun themeChoiceDefaultsToDark() {
        assertTrue(ThemeChoice.isDark(ThemeChoice.DARK, phoneIsDark = false))
        assertFalse(ThemeChoice.isDark(ThemeChoice.LIGHT, phoneIsDark = true))
        assertTrue(ThemeChoice.isDark(ThemeChoice.PHONE, phoneIsDark = true))
        assertFalse(ThemeChoice.isDark(ThemeChoice.PHONE, phoneIsDark = false))
        assertTrue("anything unknown is dark", ThemeChoice.isDark("", phoneIsDark = false))
    }
}
