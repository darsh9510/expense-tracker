package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.Change
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 5.1 checks. */
class PeriodsTest {
    private fun d(s: String) = LocalDate.parse(s)
    private val dec = Period.of(PeriodKind.MONTH, d("2026-12-05"))

    private fun e(
        type: String, paise: Long, date: String, share: Long = paise, refundOf: String? = null, reportDate: String = date,
    ) = ReportEntry("x$date$paise$type", type, paise, share, date, reportDate, refundOf, "cat_food", null, "hdfc", null, null)

    @Test fun weekRunsMondayToSunday() {
        val w = Period.of(PeriodKind.WEEK, d("2026-12-02"))
        assertEquals(d("2026-11-30"), w.start)
        assertEquals(d("2026-12-06"), w.end)
        assertEquals(d("2026-11-23"), w.previous().start)
    }

    @Test fun monthYearAndTheirPrevious() {
        assertEquals(d("2026-12-01"), dec.start)
        assertEquals(d("2026-12-31"), dec.end)
        assertEquals(Period.of(PeriodKind.MONTH, d("2026-11-01")), dec.previous())
        assertEquals("November", dec.previousName())
        assertEquals("December 2025", Period.of(PeriodKind.MONTH, d("2026-01-10")).previousName())
        val y = Period.of(PeriodKind.YEAR, d("2024-06-01"))
        assertEquals(d("2024-12-31"), y.end)
        assertEquals("2023", y.previousName())
    }

    @Test fun customComparesWithTheSameNumberOfDaysBefore() {
        val c = Period.custom(d("2026-12-01"), d("2026-12-10")).getOrThrow()
        assertEquals(Period(PeriodKind.CUSTOM, d("2026-11-21"), d("2026-11-30")), c.previous())
        assertEquals("the 10 days before", c.previousName())
        assertEquals(Period(PeriodKind.CUSTOM, d("2026-12-11"), d("2026-12-20")), c.next())
    }

    @Test fun customRangeIsChecked() {
        assertTrue(Period.custom(d("2026-12-10"), d("2026-12-01")).isFailure)
        assertTrue(Period.custom(d("2020-01-01"), d("2024-12-31")).isSuccess)
        assertTrue(Period.custom(d("2020-01-01"), d("2025-01-01")).isFailure)
    }

    @Test fun nextIsOffAfterToday() {
        assertFalse(dec.hasNext(d("2026-12-05")))
        assertTrue(dec.previous().hasNext(d("2026-12-05")))
        assertTrue(dec.isCurrent(d("2026-12-05")))
    }

    @Test fun decemberComparedWithNovember() {
        val entries = listOf(e("EXPENSE", 500_00, "2026-12-03"), e("EXPENSE", 300_00, "2026-12-04"), e("EXPENSE", 1_000_00, "2026-11-10"))
        val now = ReportMath.totals(entries, dec).spentPaise
        val before = ReportMath.totals(entries, dec.previous()).spentPaise
        assertEquals(800_00L, now)
        assertEquals("₹200 less than November (20% down)", ReportMath.changeText(Change(now, before), dec.previousName()))
    }

    @Test fun onlyYourShareOfASplitCounts() =
        assertEquals(400_00L, ReportMath.totals(listOf(e("EXPENSE", 1_200_00, "2026-12-03", share = 400_00)), dec).spentPaise)

    @Test fun linkedRefundLowersTheExpensesMonth() {
        // Dated 2 December, but its expense was in November, so it counts on the expense's date.
        val entries = listOf(
            e("EXPENSE", 1_000_00, "2026-11-20"),
            e("REFUND", 200_00, "2026-12-02", refundOf = "exp", reportDate = "2026-11-20"),
            e("EXPENSE", 500_00, "2026-12-03"),
        )
        assertEquals(500_00L, ReportMath.totals(entries, dec).spentPaise)
        assertEquals(800_00L, ReportMath.totals(entries, dec.previous()).spentPaise)
    }

    @Test fun transfersAndDebtsAreNeitherSpendingNorIncome() {
        val entries = listOf(e("TRANSFER", 5_000_00, "2026-12-03"), e("DEBT", 1_000_00, "2026-12-03"), e("INCOME", 50_000_00, "2026-12-01"), e("REFUND", 100_00, "2026-12-02"))
        val t = ReportMath.totals(entries, dec)
        assertEquals(0L, t.spentPaise)
        assertEquals(50_100_00L, t.incomePaise) // standalone cashback counts as income
    }

    @Test fun nothingBeforeHasNoPercent() {
        assertNull(Change(500_00, 0).percent)
        assertEquals("nothing in November", ReportMath.changeText(Change(500_00, 0), "November"))
        assertEquals("₹500 more than last week (25% up)", ReportMath.changeText(Change(2_500_00, 2_000_00), "last week"))
        assertEquals("the same as 2025", ReportMath.changeText(Change(100, 100), "2025"))
    }

    @Test fun labels() {
        assertEquals("December 2026", dec.label())
        assertEquals("30 Nov – 6 Dec 2026", Period.of(PeriodKind.WEEK, d("2026-12-02")).label())
        assertEquals("1 – 10 Dec 2026", Period.custom(d("2026-12-01"), d("2026-12-10")).getOrThrow().label())
    }

    /** D-34: the week wheel lists past weeks up to this one, oldest first. */
    @Test fun recentWeeksEndWithThisWeek() {
        val today = java.time.LocalDate.of(2026, 12, 10)
        val weeks = Period.recentWeeks(today, 3)
        org.junit.Assert.assertEquals(3, weeks.size)
        org.junit.Assert.assertEquals(Period.of(PeriodKind.WEEK, today), weeks.last())
        org.junit.Assert.assertEquals(weeks.last().start.minusWeeks(2), weeks.first().start)
    }
}
