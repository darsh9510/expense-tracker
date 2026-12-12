package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import com.darsh.expensetracker.feature.transactions.domain.WeeklyRecap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Spec 13.6: the Sunday evening recap. 13 Dec 2026 is a Sunday; that week runs 7 to 13 Dec. */
class WeeklyRecapTest {
    private var n = 0
    private fun row(paise: Long, cat: String, date: String, type: String = "EXPENSE", refundOf: String? = null) = EntryRow(
        id = "e${n++}", type = type, amountPaise = paise, mySharePaise = paise, date = date, time = null, note = null,
        refundOfId = refundOf, categoryId = cat, categoryName = cat.replaceFirstChar { it.uppercase() }, subcategoryName = null,
        categoryIcon = null, categoryColor = null, accountName = "Cash", toAccountName = null,
    )
    private val sunday = LocalDate.of(2026, 12, 13)
    private val longAgo = LocalDate.of(2026, 1, 1)

    /** ₹6,240 this week: Food ₹2,300 on Mon, Travel ₹3,940 on Tue... spending on 5 of the 6 finished days. */
    private fun thisWeek() = listOf(
        row(2_300_00, "food", "2026-12-07"), row(1_000_00, "travel", "2026-12-08"), row(1_000_00, "travel", "2026-12-09"),
        row(1_000_00, "travel", "2026-12-10"), row(940_00, "travel", "2026-12-12"),
    )

    @Test fun weeksRunMondayToSunday() {
        assertEquals(LocalDate.of(2026, 12, 7) to sunday, WeeklyRecap.weekOf(sunday))
        assertEquals(LocalDate.of(2026, 12, 7) to sunday, WeeklyRecap.weekOf(LocalDate.of(2026, 12, 7)))
    }

    @Test fun saysHowMuchLessThanLastWeek() {
        val last = listOf(row(7_340_00, "food", "2026-12-02"))
        val note = WeeklyRecap.note(sunday, thisWeek(), emptyList(), last, emptyList(), longAgo, hide = false)
        // Friday the 11th had no spending; Sunday isn't finished yet.
        assertEquals("This week: ₹6,240 spent, ₹1,100 less than last week. Most on Travel (₹3,940). 1 no-spend day.", note.text)
        assertFalse(note.opensEntries)
    }

    @Test fun moreThanLastWeekAndRefundsLowerSpending() {
        val week = thisWeek()
        val refund = row(240_00, "food", "2026-12-12", type = "REFUND", refundOf = week[0].id)
        val last = listOf(row(5_000_00, "food", "2026-12-01"))
        val note = WeeklyRecap.note(sunday, week + refund, listOf(refund), last, emptyList(), longAgo, hide = false)
        assertTrue(note.text, note.text.startsWith("This week: ₹6,000 spent, ₹1,000 more than last week."))
    }

    @Test fun firstWeekLeavesOutTheComparison() {
        val note = WeeklyRecap.note(sunday, thisWeek(), emptyList(), emptyList(), emptyList(), LocalDate.of(2026, 12, 7), hide = false)
        assertEquals("This week: ₹6,240 spent. Most on Travel (₹3,940). 1 no-spend day.", note.text)
    }

    @Test fun noSpendDaysCountOnlyFinishedDaysFromTheFirstEntry() {
        val week = listOf(row(100_00, "food", "2026-12-09"))
        assertEquals(5, WeeklyRecap.noSpendDays(sunday, week, longAgo))
        // Started on Wednesday: Thu, Fri, Sat.
        assertEquals(3, WeeklyRecap.noSpendDays(sunday, week, LocalDate.of(2026, 12, 9)))
        // Income isn't spending.
        assertEquals(6, WeeklyRecap.noSpendDays(sunday, listOf(row(100_00, "salary", "2026-12-09", type = "INCOME")), longAgo))
    }

    @Test fun anEmptyWeekAsksAndOpensEntries() {
        val note = WeeklyRecap.note(sunday, emptyList(), emptyList(), thisWeek(), emptyList(), longAgo, hide = false)
        assertEquals("No entries this week. Anything to add?", note.text)
        assertTrue(note.opensEntries)
    }

    @Test fun hideAmountsShowsNoAmounts() {
        val note = WeeklyRecap.note(sunday, thisWeek(), emptyList(), emptyList(), emptyList(), longAgo, hide = true)
        assertFalse(note.text.contains("₹"))
        assertEquals("Your week's recap is ready", note.text)
    }

    @Test fun dueOnlyOnSundayAfterTheTimeAndOnce() {
        val seven = LocalTime.of(19, 0)
        assertFalse(WeeklyRecap.isDue(sunday.atTime(18, 59), seven, null))
        assertTrue(WeeklyRecap.isDue(sunday.atTime(19, 0), seven, null))
        // Phone off at 7 PM: still shows at 11 PM, but not on Monday.
        assertTrue(WeeklyRecap.isDue(sunday.atTime(23, 0), seven, null))
        assertFalse(WeeklyRecap.isDue(sunday.plusDays(1).atTime(8, 0), seven, null))
        assertFalse(WeeklyRecap.isDue(sunday.atTime(20, 0), seven, sunday))
    }

    @Test fun nextIsTheComingSundayAtTheTime() {
        val seven = LocalTime.of(19, 0)
        assertEquals(sunday.atTime(19, 0), WeeklyRecap.next(LocalDateTime.of(2026, 12, 10, 9, 0), seven, null))
        assertEquals(sunday.atTime(19, 0), WeeklyRecap.next(sunday.atTime(10, 0), seven, null))
        assertEquals(sunday.atTime(21, 0), WeeklyRecap.next(sunday.atTime(21, 0), seven, null))
        assertEquals(sunday.plusDays(7).atTime(19, 0), WeeklyRecap.next(sunday.atTime(21, 0), seven, sunday))
    }
}
