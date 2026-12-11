package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.CategoryPart
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 10.4 item 4: "Where it went" lists every category, and the amounts add up to Spent. */
class WhereItWentTest {
    private var n = 0
    private fun row(type: String, paise: Long, cat: String?, sub: String? = null, refundOf: String? = null) = EntryRow(
        id = "e${n++}", type = type, amountPaise = paise, mySharePaise = paise, date = "2026-12-0${(n % 9) + 1}", time = null, note = null,
        refundOfId = refundOf, categoryId = cat, categoryName = cat?.uppercase(), subcategoryName = sub, categoryIcon = null, categoryColor = null,
        accountName = "Cash", toAccountName = null,
    )

    @Test fun everyCategoryIsListedBiggestFirstAndAddsUpToSpent() {
        val cats = listOf("a" to 700L, "b" to 100L, "c" to 300L, "d" to 50L, "e" to 900L, "f" to 20L, "g" to 400L)
        val entries = cats.map { (c, p) -> row("EXPENSE", p * 100, c) } + row("INCOME", 50_000_00, "salary")
        val s = EntryList.summary(entries, top = Int.MAX_VALUE)
        assertEquals(7, s.topCategories.size)
        assertEquals(listOf("e", "a", "g", "c", "b", "d", "f"), s.topCategories.map { it.categoryId })
        assertEquals(s.spentPaise, s.topCategories.sumOf { it.paise })
        // Home's card still shows only the top 3.
        assertEquals(3, EntryList.summary(entries).topCategories.size)
    }

    @Test fun aCategorySplitsIntoSubcategoriesWithRefundsLast() {
        val entries = listOf(
            row("EXPENSE", 300_00, "food", "Lunch"), row("EXPENSE", 500_00, "food", "Dinner"),
            row("EXPENSE", 200_00, "food", "Lunch"), row("EXPENSE", 100_00, "food"), row("EXPENSE", 999_00, "travel"),
        )
        val refunds = listOf(row("REFUND", 50_00, "food", refundOf = "x"))
        val parts = EntryList.categoryParts(entries, refunds, "food")
        assertEquals(
            listOf(CategoryPart("Lunch", 500_00), CategoryPart("Dinner", 500_00), CategoryPart("No subcategory", 100_00), CategoryPart("Refunds", -50_00)),
            parts.sortedWith(compareByDescending<CategoryPart> { it.paise }.thenByDescending { it.name }),
        )
        val total = EntryList.summary(entries, refunds, top = Int.MAX_VALUE).topCategories.first { it.categoryId == "food" }.paise
        assertEquals(total, parts.sumOf { it.paise })
    }

    @Test fun percentsRoundHalfUp() {
        assertEquals(33, EntryList.percentOf(1, 3))
        assertEquals(67, EntryList.percentOf(2, 3))
        assertEquals(0, EntryList.percentOf(5, 0))
    }
}
