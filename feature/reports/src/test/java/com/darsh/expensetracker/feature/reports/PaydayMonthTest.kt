package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.core.common.PayMonth
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.SpendingCalendar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 18.1: Reports' Month and the calendar follow a month that starts on payday. */
class PaydayMonthTest {
    @Before fun payday() = PayMonth.setDay(25)
    @After fun back() = PayMonth.setDay(1)

    @Test fun theMonthPeriodRunsFrom25thTo24th() {
        val p = Period.of(PeriodKind.MONTH, LocalDate.of(2026, 12, 23))
        assertEquals(LocalDate.of(2026, 11, 25), p.start)
        assertEquals(LocalDate.of(2026, 12, 24), p.end)
        assertEquals("December 2026", p.label())
        assertEquals("November", p.previousName())
        assertEquals(LocalDate.of(2026, 12, 25), p.next().start)
        assertEquals(LocalDate.of(2026, 10, 25), p.previous().start)
    }

    @Test fun theCalendarShowsThePeriodsDays() {
        val m = SpendingCalendar.month(emptyList(), YearMonth.of(2026, 12), LocalDate.of(2026, 12, 30))
        val days = m.weeks.flatten().filterNotNull()
        assertEquals(LocalDate.of(2026, 11, 25), days.first().date)
        assertEquals(LocalDate.of(2026, 12, 24), days.last().date)
        assertEquals(30, days.size)
    }
}
