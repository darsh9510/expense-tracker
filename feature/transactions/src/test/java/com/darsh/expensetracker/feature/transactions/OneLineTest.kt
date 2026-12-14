package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.OneLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 15.2 checks. */
class OneLineTest {
    private fun cat(id: String, name: String, kind: CategoryKind = CategoryKind.EXPENSE, parent: String? = null) =
        CategoryItem(id, name, kind, parent, "icon", "#000000", isArchived = false, sortOrder = 0)

    private val categories = listOf(
        cat("food", "Food"), cat("chai", "Chai", parent = "food"), cat("rent", "Rent"),
        cat("salary", "Salary", CategoryKind.INCOME), cat("travel", "Travel"),
    )
    private val accounts = listOf("cash" to "Cash", "hdfc" to "HDFC", "card" to "Credit Card", "sbi" to "S.B.I")

    @Test fun amountCategoryAndAccount() {
        val r = OneLine.read("120 chai cash", categories, accounts)
        assertEquals("120", r.amountText)
        assertEquals("food", r.categoryId)
        assertEquals("chai", r.subcategoryId)
        assertEquals("cash", r.accountId)
        assertFalse(r.income)
        assertEquals("", r.note)
    }

    @Test fun thousandsAndIncome() {
        val r = OneLine.read("1.5k rent hdfc", categories, accounts)
        assertEquals("1500", r.amountText)
        assertEquals("rent", r.categoryId)
        assertEquals("hdfc", r.accountId)
        val s = OneLine.read("+50000 salary", categories, accounts)
        assertTrue(s.income)
        assertEquals("50000", s.amountText)
        assertEquals("salary", s.categoryId)
        assertEquals("1250", OneLine.read("1,250 food", categories, accounts).amountText)
        assertEquals("120+45", OneLine.read("120+45 food", categories, accounts).amountText)
    }

    @Test fun leftOverWordsAreTheNote() {
        val r = OneLine.read("chai with Rahul 40", categories, accounts)
        assertEquals("40", r.amountText)
        assertEquals("chai", r.subcategoryId)
        assertEquals("with Rahul", r.note)
    }

    @Test fun noCategoryWordKeepsTheCategory() {
        val r = OneLine.read("120 tea", categories, accounts)
        assertNull(r.categoryId)
        assertEquals("tea", r.note)
        val form = EntryForm(type = EntryType.EXPENSE, categoryId = "travel", accountId = "hdfc", date = "2026-12-14")
        val after = OneLine.apply(form, r)
        assertEquals("travel", after.categoryId)
        assertEquals("hdfc", after.accountId)
        assertEquals("120", after.amountText)
    }

    @Test fun firstCategoryWinsAndNamesOfTwoWords() {
        assertEquals("food", OneLine.read("food rent 500", categories, accounts).categoryId)
        assertEquals("card", OneLine.read("500 travel credit card", categories, accounts).accountId)
        assertEquals("sbi", OneLine.read("500 rent sbi", categories, accounts).accountId)
    }

    @Test fun inOrFromMakesItTheAccount() {
        val both = categories + cat("cashcat", "Cash")
        assertEquals("cashcat", OneLine.read("200 cash", both, accounts).categoryId)
        val r = OneLine.read("200 food in cash", both, accounts)
        assertEquals("food", r.categoryId)
        assertEquals("cash", r.accountId)
        assertEquals("", r.note)
    }
}
