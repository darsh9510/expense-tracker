package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import com.darsh.expensetracker.feature.reports.domain.SpendingCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 5.6 checks. */
class CalendarTest {
    private var n = 0
    private fun e(paise: Long, date: String, type: String = "EXPENSE") = ReportEntry("e${n++}", type, paise, paise, date, date, null, "food", null, "a", null, null)
    private val dec = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 10)

    @Test fun dayTotals() {
        val m = SpendingCalendar.month(listOf(e(300_00, "2026-12-04"), e(200_00, "2026-12-04"), e(1_000_00, "2026-12-04", "INCOME")), dec, today)
        val day = m.weeks.flatten().filterNotNull().single { it.date.dayOfMonth == 4 }
        assertEquals(500_00L, day.spentPaise)
        assertEquals(1f, day.shade)
    }

    @Test fun weeksStartOnMonday() {
        // 1 December 2026 is a Tuesday.
        val m = SpendingCalendar.month(emptyList(), dec, today)
        assertNull(m.weeks.first()[0])
        assertEquals(1, m.weeks.first()[1]!!.date.dayOfMonth)
        assertTrue(m.weeks.all { it.size == 7 })
        assertTrue(m.weeks.flatten().filterNotNull().single { it.date.dayOfMonth == 11 }.isFuture)
    }

    @Test fun dailyAverageSoFar() {
        val m = SpendingCalendar.month(listOf(e(5_000_00, "2026-12-02")), dec, today)
        assertEquals(500_00L, m.dailyAveragePaise)
        val nov = SpendingCalendar.month(listOf(e(3_000_00, "2026-11-02")), YearMonth.of(2026, 11), today)
        assertEquals(100_00L, nov.dailyAveragePaise)
    }

    @Test fun dayTotalsAddUpToTheMonth() {
        val entries = listOf(e(300_00, "2026-12-01"), e(450_50, "2026-12-07"), e(99_99, "2026-12-31"))
        val m = SpendingCalendar.month(entries, dec, today)
        assertEquals(ReportMath.spent(entries), m.totalPaise)
    }
}
