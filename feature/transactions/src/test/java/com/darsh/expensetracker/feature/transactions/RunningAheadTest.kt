package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import com.darsh.expensetracker.feature.transactions.domain.RunningAhead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 13.5: a category running ahead of its usual. */
class RunningAheadTest {
    private var n = 0
    private fun row(paise: Long, cat: String, date: String) = EntryRow(
        id = "e${n++}", type = "EXPENSE", amountPaise = paise, mySharePaise = paise, date = date, time = null, note = null,
        refundOfId = null, categoryId = cat, categoryName = cat.replaceFirstChar { it.uppercase() }, subcategoryName = null,
        categoryIcon = null, categoryColor = null, accountName = "Cash", toAccountName = null,
    )
    private val first = YearMonth.of(2025, 1)

    /** ₹3,000 a month for Sep, Oct and Nov, in two entries each. */
    private fun usualFood(perMonth: Long = 3_000_00) = listOf("2026-09", "2026-10", "2026-11").flatMap { m ->
        listOf(row(perMonth / 2, "food", "$m-03"), row(perMonth / 2, "food", "$m-20"))
    }

    @Test fun spending1Point6TimesTheUsualPaceIsAhead() {
        // Day 10 of 31: usual by now is 3000 x 10 / 31 = ₹967. Spent ₹1,600.
        val entries = usualFood() + row(1_600_00, "food", "2026-12-04")
        val a = RunningAhead.find(entries, emptyList(), LocalDate.of(2026, 12, 10), first)!!
        assertEquals("food", a.categoryId)
        assertEquals(1_600_00L, a.spentPaise)
        assertEquals(967_00L, a.usualByNowPaise)
        assertEquals("Food is running ahead: ₹1,600 so far, you usually spend about ₹967 by now.", a.text)
    }

    @Test fun lessThan500OverIsNotFlagged() {
        val entries = usualFood(600_00) + row(400_00, "food", "2026-12-04")
        assertNull(RunningAhead.find(entries, emptyList(), LocalDate.of(2026, 12, 10), first))
    }

    @Test fun nothingBeforeThe5th() {
        val entries = usualFood() + row(5_000_00, "food", "2026-12-02")
        assertNull(RunningAhead.find(entries, emptyList(), LocalDate.of(2026, 12, 4), first))
    }

    @Test fun onceAMonthPaymentsAreNeverFlagged() {
        val entries = listOf("2026-09", "2026-10", "2026-11").map { row(18_000_00, "rent", "$it-01") } + row(18_000_00, "rent", "2026-12-01")
        assertNull(RunningAhead.find(entries, emptyList(), LocalDate.of(2026, 12, 6), first))
    }

    @Test fun lessThanTwoMonthsOfHistoryIsNeverFlagged() {
        val entries = usualFood() + row(5_000_00, "food", "2026-12-04")
        assertNull(RunningAhead.find(entries, emptyList(), LocalDate.of(2026, 12, 10), YearMonth.of(2026, 11)))
    }

    @Test fun aClosedCategoryStaysClosedToday() {
        val entries = usualFood() + row(5_000_00, "food", "2026-12-04")
        assertNull(RunningAhead.find(entries, emptyList(), LocalDate.of(2026, 12, 10), first, closed = "food"))
    }
}
