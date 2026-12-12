package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 13.7. Today is Sunday 13 Dec 2026; the last 7 days are Sun 6 to Sat 12. */
class CatchUpTest {
    private val today = LocalDate.of(2026, 12, 13)
    private val longAgo = LocalDate.of(2026, 1, 1)
    private fun d(day: Int) = LocalDate.of(2026, 12, day)

    @Test fun everyDayButTueAndWedNamesThem() {
        val hand = setOf(d(6), d(7), d(10), d(11), d(12))
        val missed = CatchUp.missed(today, longAgo, hand, emptySet())
        assertEquals(listOf(d(8), d(9)), missed)
        assertEquals("Nothing added on Tue and Wed.", CatchUp.line(missed))
        assertEquals("Wed", CatchUp.chip(d(9)))
    }

    @Test fun threeDaysAreNamedMoreAreCounted() {
        assertEquals("Nothing added on Mon, Tue and Wed.", CatchUp.line(listOf(d(7), d(8), d(9))))
        assertEquals("Nothing added on Tue.", CatchUp.line(listOf(d(8))))
        val missed = CatchUp.missed(today, longAgo, setOf(d(11), d(12)), emptySet()) // Sun 6 to Thu 10
        assertEquals("Nothing added on 5 of the last 7 days.", CatchUp.line(missed))
    }

    @Test fun checkedDaysAndDaysBeforeTheFirstEntryAreNotMissed() {
        val hand = setOf(d(10), d(11), d(12))
        // "Nothing to add" on Tuesday, first entry on Tuesday: only Wed is left.
        assertEquals(listOf(d(9)), CatchUp.missed(today, d(8), hand, setOf(d(8))))
        assertTrue(CatchUp.missed(today, null, emptySet(), emptySet()).isEmpty())
    }

    @Test fun todayNeverCountsAndNothingMissedHasNoLine() {
        val all = (6..12).map(::d).toSet()
        assertTrue(CatchUp.missed(today, longAgo, all, emptySet()).isEmpty())
        assertNull(CatchUp.line(emptyList()))
    }

    @Test fun savedDaysKeepOnlyTheLastSeven() {
        val text = CatchUp.encode(setOf(d(1), d(6), d(9)), today)
        assertEquals("2026-12-06,2026-12-09", text)
        assertEquals(setOf(d(6), d(9)), CatchUp.decode(text))
        assertTrue(CatchUp.decode("").isEmpty())
    }
}
