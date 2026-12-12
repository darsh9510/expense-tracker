package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.CalendarDay
import com.darsh.expensetracker.feature.reports.domain.CalendarMonth
import com.darsh.expensetracker.feature.reports.domain.NoSpend
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportFilter
import com.darsh.expensetracker.feature.reports.domain.SpendingCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 12.2: no-spend days on the Reports calendar. */
class NoSpendDaysTest {
    private var n = 0
    private fun e(paise: Long, date: String, type: String = "EXPENSE", category: String? = "food", refundOf: String? = null, share: Long = paise) =
        ReportEntry("e${n++}", type, paise, share, date, date, refundOf, category, null, "a", null, null)
    private val dec = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 12)
    private val first = LocalDate.of(2026, 11, 1)
    private fun CalendarMonth.day(d: Int): CalendarDay = weeks.flatten().filterNotNull().single { it.date.dayOfMonth == d }

    @Test fun transfersAndIncomeAloneLeaveANoSpendDay() {
        val m = SpendingCalendar.month(listOf(e(5_000_00, "2026-12-03", "TRANSFER", null), e(20_000_00, "2026-12-03", "INCOME", "salary")), dec, today, first)
        assertTrue(m.day(3).noSpend)
    }

    @Test fun loansAndSettleUpsAreNotSpending() {
        val m = SpendingCalendar.month(listOf(e(500_00, "2026-12-04", "DEBT", null)), dec, today, first)
        assertTrue(m.day(4).noSpend)
    }

    @Test fun tenRupeesSpentIsNotANoSpendDay() {
        val m = SpendingCalendar.month(listOf(e(10_00, "2026-12-05")), dec, today, first)
        assertFalse(m.day(5).noSpend)
    }

    @Test fun aFullRefundDoesNotUndoTheSpending() {
        val buy = e(800_00, "2026-12-06")
        val back = e(800_00, "2026-12-06", "REFUND", refundOf = buy.id)
        assertFalse(SpendingCalendar.month(listOf(buy, back), dec, today, first).day(6).noSpend)
    }

    @Test fun aBillSomeoneElsePaidWithYourShareCounts() {
        val m = SpendingCalendar.month(listOf(e(1_200_00, "2026-12-07", share = 400_00)), dec, today, first)
        assertFalse(m.day(7).noSpend)
    }

    @Test fun todayIsNeverMarkedAndTheCountIsOutOfFinishedDays() {
        val m = SpendingCalendar.month(emptyList(), dec, today, first)
        assertFalse(m.day(12).noSpend)
        assertFalse(m.day(20).noSpend)
        assertEquals(11, m.countedDays)
        assertEquals(11, m.noSpendDays)
        assertEquals("No-spend days: 11 of 11 so far", NoSpend.line(m, today))
    }

    @Test fun daysBeforeTheFirstEntryAreNeitherMarkedNorCounted() {
        val m = SpendingCalendar.month(listOf(e(100_00, "2026-12-08")), dec, today, LocalDate.of(2026, 12, 8))
        assertFalse(m.day(7).noSpend)
        assertFalse(m.day(8).noSpend)
        assertTrue(m.day(9).noSpend)
        assertEquals(4, m.countedDays) // 8, 9, 10, 11
        assertEquals(3, m.noSpendDays)
    }

    @Test fun noEntriesEverMeansNoRingsAndNoLine() {
        val m = SpendingCalendar.month(emptyList(), dec, today, null)
        assertEquals(0, m.noSpendDays)
        assertNull(NoSpend.line(m, today))
    }

    @Test fun movingTheDaysOnlyExpenseToTrashMakesItANoSpendDay() {
        val lunch = e(250_00, "2026-12-09")
        assertFalse(SpendingCalendar.month(listOf(lunch), dec, today, first).day(9).noSpend)
        // Trash: the entry is no longer in the list the calendar gets.
        assertTrue(SpendingCalendar.month(emptyList(), dec, today, first).day(9).noSpend)
    }

    @Test fun aPastMonthSaysOutOfAllItsDays() {
        val nov = SpendingCalendar.month(listOf(e(100_00, "2026-11-03")), YearMonth.of(2026, 11), today, first)
        assertEquals("No-spend days: 29 of 30", NoSpend.line(nov, today))
    }

    @Test fun withTheFoodFilterTheLineNamesIt() {
        val list = listOf(e(300_00, "2026-12-02", category = "food"), e(900_00, "2026-12-03", category = "travel"))
        val food = ReportFilter(categories = setOf("food")).apply(list)
        val m = SpendingCalendar.month(food, dec, today, first)
        assertFalse(m.day(2).noSpend)
        assertTrue(m.day(3).noSpend)
        assertEquals("Days without Food: 10 of 11 so far", NoSpend.line(m, today, "Food"))
    }
}
