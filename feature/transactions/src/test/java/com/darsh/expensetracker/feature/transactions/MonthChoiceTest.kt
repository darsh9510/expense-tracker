package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.MonthChoice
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
}
