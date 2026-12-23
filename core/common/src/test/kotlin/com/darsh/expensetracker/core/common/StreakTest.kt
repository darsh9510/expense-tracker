package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Spec 17.9: days in a row, counted by the day you saved. */
class StreakTest {
    private val today = LocalDate.of(2026, 12, 22)
    private fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()

    @Test fun threeDaysInARow() {
        val s = Streak.of(today, days(0, 1, 2))
        assertEquals(Streak.State(3, true), s)
        assertEquals("3 days in a row", Streak.line(s))
    }

    @Test fun aNothingToAddDayCounts() {
        // Saved entries on 0 and 2; Nothing to add on 1.
        val logged = days(0, 2) + Streak.decode(today.minusDays(1).toString())
        assertEquals(3, Streak.of(today, logged).days)
    }

    @Test fun aMissedDayEndsIt() {
        assertEquals(1, Streak.of(today, days(0, 2, 3, 4)).days)
        assertNull(Streak.line(Streak.of(today, days(0, 2, 3, 4))))
    }

    @Test fun beforeMidnightYesterdaysCountStillShows() {
        val s = Streak.of(today, days(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12))
        assertEquals(Streak.State(12, false), s)
        assertEquals("12 days in a row · add today's to keep it", Streak.line(s))
    }

    @Test fun oneDayIsntShown() {
        assertNull(Streak.line(Streak.of(today, days(0))))
    }

    @Test fun storedDaysKeepTheLast400() {
        val text = Streak.encode(setOf(today, today.minusDays(1), today.minusDays(401)), today)
        assertEquals("2026-12-21,2026-12-22", text)
        assertEquals(setOf(today, today.minusDays(1)), Streak.decode(text))
        assertEquals(emptySet<LocalDate>(), Streak.decode(""))
    }
}

/** Spec 17.9: the streak line can be turned off in the Home editor, and that's remembered. */
class StreakHomeOptionTest {
    @Test fun turnedOffIsRemembered() {
        val off = HomeLayout.DEFAULT.copy(options = HomeOptions(showStreak = false))
        assertEquals(false, HomeLayout.decode(off.encode()).options.showStreak)
        assertEquals(true, HomeLayout.decode("").options.showStreak)
    }
}
