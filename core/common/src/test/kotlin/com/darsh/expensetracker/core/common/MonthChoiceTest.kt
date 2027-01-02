package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

/** D-33: Entries' month is picked with wheels, never in the future. */
class MonthChoiceTest {
    private val now = YearMonth.of(2026, 12)

    @Test fun pastMonthsArePicked() {
        assertEquals(YearMonth.of(2025, 3), MonthChoice.pick(2025, 2, now))
        assertEquals(now, MonthChoice.pick(2026, 11, now))
    }

    @Test fun futureMonthsFallBackToThisMonth() {
        val may = YearMonth.of(2026, 5)
        assertEquals(may, MonthChoice.pick(2026, 7, may))
    }

    @Test fun yearsEndThisYear() {
        val years = MonthChoice.years(now)
        assertEquals(2026, years.last())
        assertEquals(2011, years.first())
        assertEquals(12, MonthChoice.monthNames.size)
    }

    // Spec 21.1: planned entries open up their months.
    private val jan = YearMonth.of(2027, 1)

    @Test fun theLastMonthIsTheFurthestPlannedEntrys() {
        assertEquals(jan, MonthChoice.last(null, jan))
        assertEquals(jan, MonthChoice.last(java.time.LocalDate.of(2026, 12, 20), jan))
        assertEquals(YearMonth.of(2027, 2), MonthChoice.last(java.time.LocalDate.of(2027, 2, 10), jan))
    }

    @Test fun theMonthWheelStopsAtTheLastMonth() {
        assertEquals(listOf("January"), MonthChoice.months(2027, jan))
        assertEquals(listOf("January", "February"), MonthChoice.months(2027, YearMonth.of(2027, 2)))
        assertEquals(12, MonthChoice.months(2026, jan).size)
    }

    @Test fun theYearWheelReachesThePlannedYearAndKeepsTheOldest() {
        val years = MonthChoice.years(YearMonth.of(2028, 3), jan)
        assertEquals(2028, years.last())
        assertEquals(2012, years.first())
    }
}
