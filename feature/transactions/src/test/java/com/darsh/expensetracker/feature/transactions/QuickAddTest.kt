package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.QuickAdd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks from specs/v0.9/9.1-quick-add.md that need no database. */
class QuickAddTest {
    private fun cat(id: String, kind: CategoryKind = CategoryKind.EXPENSE, order: Int = 0, archived: Boolean = false, parent: String? = null) =
        CategoryItem(id, id.replaceFirstChar { it.uppercase() }, kind, parent, "Category", "#000000", archived, order)

    private val all = listOf(
        cat("bills", order = 0), cat("food", order = 1), cat("rent", order = 2), cat("travel", order = 3),
        cat("old", order = 4, archived = true), cat("snacks", parent = "food"), cat("salary", CategoryKind.INCOME),
    )

    @Test fun mostUsedCategoriesComeFirst() {
        val top = QuickAdd.topCategories(all, mapOf("food" to 10, "travel" to 5, "rent" to 1), EntryType.EXPENSE)
        assertEquals(listOf("food", "travel", "rent", "bills"), top.map { it.category.id })
    }

    @Test fun onlyTheRightKindAndNoArchivedOnes() {
        assertEquals(listOf("salary"), QuickAdd.topCategories(all, emptyMap(), EntryType.INCOME).map { it.category.id })
        assertFalse(QuickAdd.topCategories(all, mapOf("old" to 50), EntryType.EXPENSE).any { it.category.id == "old" })
    }

    @Test fun saveIsGreyedOutUntilAmountAndCategory() {
        val f = QuickAdd.blank(EntryType.EXPENSE, "cash", "2026-12-10")
        assertFalse(QuickAdd.canSave(f))
        assertFalse(QuickAdd.canSave(f.copy(amountText = "250")))
        assertFalse(QuickAdd.canSave(f.copy(amountText = "0", categoryId = "food")))
        assertFalse(QuickAdd.canSave(f.copy(amountText = "", categoryId = "food")))
        assertTrue(QuickAdd.canSave(f.copy(amountText = "250.50", categoryId = "food")))
    }

    @Test fun moreDetailsCarriesEverythingTyped() {
        val f = EntryForm(amountText = "120", categoryId = "food", accountId = "upi", date = "2026-12-09", note = "chai")
        val p = QuickAdd.prefillOf(f)
        assertEquals(12000L, p.amountPaise)
        assertEquals("food", p.categoryId)
        assertEquals("upi", p.accountId)
        assertEquals("2026-12-09", p.date)
        assertEquals("chai", p.note)
        assertEquals(EntryType.EXPENSE, p.type)
    }

    @Test fun closingAsksOnlyWithAnAmount() {
        val f = QuickAdd.blank(EntryType.EXPENSE, "cash", "2026-12-10")
        assertFalse(QuickAdd.asksToDiscard(f.copy(categoryId = "food")))
        assertTrue(QuickAdd.asksToDiscard(f.copy(amountText = "5")))
    }

    @Test fun savedLine() {
        assertEquals("Added ₹250 to Food", QuickAdd.savedText(25000, "Food"))
    }
}
