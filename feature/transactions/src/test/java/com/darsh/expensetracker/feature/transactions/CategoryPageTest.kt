package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.CategoryPage
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

/** Spec 13.3: one page per category. */
class CategoryPageTest {
    private var n = 0
    private fun row(type: String, paise: Long, cat: String?, date: String, sub: String? = null, refundOf: String? = null, id: String = "e${n++}") = EntryRow(
        id = id, type = type, amountPaise = paise, mySharePaise = paise, date = date, time = null, note = null,
        refundOfId = refundOf, categoryId = cat, categoryName = cat, subcategoryName = sub, categoryIcon = null, categoryColor = null,
        accountName = "Cash", toAccountName = null,
    )
    private val dec = YearMonth.of(2026, 12)

    @Test fun theMonthTotalMatchesWhereItWent() {
        val entries = listOf(
            row("EXPENSE", 300_00, "food", "2026-12-02", "Lunch", id = "x"), row("EXPENSE", 500_00, "food", "2026-12-05"),
            row("EXPENSE", 900_00, "travel", "2026-12-03"), row("INCOME", 50_000_00, "salary", "2026-12-01"),
        )
        val refunds = listOf(row("REFUND", 50_00, "food", "2026-12-09", "Lunch", refundOf = "x"))
        val page = CategoryPage.monthTotals(entries, refunds, "food", income = false)[dec]
        val where = EntryList.summary(entries, refunds, top = Int.MAX_VALUE).topCategories.first { it.categoryId == "food" }.paise
        assertEquals(where, page)
        assertEquals(750_00L, page)
    }

    @Test fun aRefundCountsInTheMonthOfItsExpense() {
        val entries = listOf(row("EXPENSE", 1_000_00, "food", "2026-11-28", id = "nov"), row("EXPENSE", 200_00, "food", "2026-12-02"))
        val refunds = listOf(row("REFUND", 300_00, "food", "2026-12-03", refundOf = "nov"))
        val totals = CategoryPage.monthTotals(entries, refunds, "food", income = false)
        assertEquals(700_00L, totals[YearMonth.of(2026, 11)])
        assertEquals(200_00L, totals[dec])
    }

    @Test fun theUsualIsTheAverageOfTheThreeMonthsBefore() {
        val totals = mapOf(YearMonth.of(2026, 9) to 3_000_00L, YearMonth.of(2026, 10) to 2_000_00L, YearMonth.of(2026, 11) to 1_000_00L, dec to 9_999_00L)
        assertEquals(CategoryPage.Usual(2_000_00, 3), CategoryPage.usual(totals, dec, YearMonth.of(2025, 1)))
    }

    @Test fun withLessHistoryTheUsualUsesTheMonthsThereAre() {
        val totals = mapOf(YearMonth.of(2026, 10) to 2_000_00L, YearMonth.of(2026, 11) to 1_000_00L)
        val u = CategoryPage.usual(totals, dec, YearMonth.of(2026, 10))!!
        assertEquals(CategoryPage.Usual(1_500_00, 2), u)
        assertEquals("Usual ₹1,500 a month (2 months)", CategoryPage.usualLine(u))
        assertNull(CategoryPage.usual(totals, dec, dec))
    }

    @Test fun subcategoriesAddUpToTheCategory() {
        val entries = listOf(
            row("EXPENSE", 300_00, "food", "2026-12-02", "Lunch"), row("EXPENSE", 500_00, "food", "2026-12-05", "Dinner"),
            row("EXPENSE", 100_00, "food", "2026-12-06"),
        )
        val all = CategoryPage.monthTotals(entries, emptyList(), "food", false)[dec]!!
        val parts = listOf("Lunch", "Dinner", EntryList.NO_SUBCATEGORY).sumOf { CategoryPage.monthTotals(entries, emptyList(), "food", false, it)[dec] ?: 0 }
        assertEquals(all, parts)
    }

    @Test fun incomeCategoriesAddUpIncome() {
        val entries = listOf(row("INCOME", 50_000_00, "salary", "2026-12-01"), row("EXPENSE", 100_00, "salary", "2026-12-02"))
        assertEquals(50_000_00L, CategoryPage.monthTotals(entries, emptyList(), "salary", income = true)[dec])
    }

    @Test fun theCompareLineSaysMoreOrLess() {
        assertEquals("₹2,300 less than last month", CategoryPage.compareLine(1_000_00, 3_300_00))
        assertEquals("₹800 more than last month", CategoryPage.compareLine(1_800_00, 1_000_00))
        assertEquals("Same as last month", CategoryPage.compareLine(500_00, 500_00))
    }
}
