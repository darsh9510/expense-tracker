package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Checks from specs/v0.2/2.13-list-home.md that need no database. */
class EntryListTest {
    private fun row(type: String, paise: Long, date: String, cat: String? = "food", share: Long = paise) = EntryRow(
        id = "$type-$paise-$date", type = type, amountPaise = paise, mySharePaise = share, date = date, time = null, note = null,
        categoryId = cat, categoryName = cat, subcategoryName = null, categoryIcon = null, categoryColor = null,
        accountName = "Cash", toAccountName = null,
    )

    private val entries = listOf(
        row("EXPENSE", 250_00, "2026-12-05"),
        row("TRANSFER", 5_000_00, "2026-12-05", cat = null),
        row("INCOME", 50_000_00, "2026-12-05", cat = "salary"),
        row("EXPENSE", 100_00, "2026-12-04", cat = "travel"),
        row("EXPENSE", 40_00, "2026-12-04"),
        row("EXPENSE", 900_00, "2026-12-01", cat = "bills"),
        row("EXPENSE", 10_00, "2026-12-01", cat = "gifts"),
    )

    @Test fun dayTotalsAndTheMonthTotalMatchTheEntries() {
        val days = EntryList.byDay(entries)
        assertEquals(listOf("2026-12-05", "2026-12-04", "2026-12-01"), days.map { it.date })
        assertEquals(listOf(250_00L, 140_00L, 910_00L), days.map { it.spentPaise })
        val s = EntryList.summary(entries)
        assertEquals(days.sumOf { it.spentPaise }, s.spentPaise)
        assertEquals(1_300_00L, s.spentPaise)
        assertEquals(50_000_00L, s.incomePaise)
    }

    @Test fun transfersDontChangeDayTotals() {
        val without = EntryList.byDay(entries.filter { it.type != "TRANSFER" })
        assertEquals(without.map { it.spentPaise }, EntryList.byDay(entries).map { it.spentPaise })
    }

    @Test fun topThreeCategoriesBySpending() {
        val top = EntryList.summary(entries).topCategories
        assertEquals(listOf("bills", "food", "travel"), top.map { it.categoryId })
        assertEquals(listOf(900_00L, 290_00L, 100_00L), top.map { it.paise })
    }

    @Test fun onlyMyShareCounts() {
        assertEquals(30_00L, EntryList.summary(listOf(row("EXPENSE", 90_00, "2026-12-01", share = 30_00))).spentPaise)
    }

    @Test fun monthRangeCoversTheWholeMonth() {
        assertEquals("2026-02-01" to "2026-02-28", EntryList.monthRange(YearMonth.of(2026, 2)))
    }

    @Test fun dayLabels() {
        val today = LocalDate.of(2026, 12, 5)
        assertEquals("Today", EntryList.dayLabel("2026-12-05", today))
        assertEquals("Yesterday", EntryList.dayLabel("2026-12-04", today))
        assertEquals("Tue, 1 Dec", EntryList.dayLabel("2026-12-01", today))
    }

    // Spec 2.6: refunds.

    private fun refund(paise: Long, of: String?, cat: String?, date: String = "2026-12-20") =
        row("REFUND", paise, date, cat = cat).copy(id = "r-$paise", refundOfId = of)

    @Test fun aRefundLowersItsCategoryAndTheMonth() {
        val shopping = listOf(row("EXPENSE", 1_999_00, "2026-12-03", cat = "shopping"))
        val s = EntryList.summary(shopping, refundsOfMonth = listOf(refund(499_00, of = "x", cat = "shopping", date = "2027-01-02")))
        assertEquals(1_500_00L, s.spentPaise)
        assertEquals(1_500_00L, s.topCategories.single { it.categoryId == "shopping" }.paise)
    }

    @Test fun standaloneCashbackIsIncome() {
        val s = EntryList.summary(listOf(refund(50_00, of = null, cat = "cat_cashback")))
        assertEquals(50_00L, s.incomePaise)
        assertEquals(0L, s.spentPaise)
    }

    @Test fun aLinkedRefundIsNotIncome() {
        val s = EntryList.summary(listOf(refund(499_00, of = "x", cat = "shopping")))
        assertEquals(0L, s.incomePaise)
    }
}
