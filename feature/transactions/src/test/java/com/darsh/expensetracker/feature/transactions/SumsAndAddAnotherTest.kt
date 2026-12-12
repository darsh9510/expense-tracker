package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.transactions.domain.AddAnother
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 12.8 checks: a sum in the amount box saves its result, and Save and add another keeps the right things. */
class SumsAndAddAnotherTest {
    private fun expense(amount: String) = EntryForm(type = EntryType.EXPENSE, amountText = amount, categoryId = "food", accountId = "upi", date = "2026-12-12")

    private fun saved(amount: String): Long? = (expense(amount).validate() as? EntryForm.Result.Valid)?.amountPaise

    @Test fun sumsSaveTheirResult() {
        assertEquals(19_500L, saved("120+45+30"))
        assertEquals(10_001L, saved("99.99+0.02"))
        assertEquals(10_000L, saved("100-"))
    }

    @Test fun aSumOfZeroOrLessCantBeSaved() {
        val r = expense("50-80").validate()
        assertTrue(r is EntryForm.Result.Invalid)
        assertEquals("The amount must be more than ₹0.", (r as EntryForm.Result.Invalid).message)
    }

    @Test fun addAnotherKeepsTypeDateAndAccount() {
        val f = expense("220").copy(
            type = EntryType.INCOME, subcategoryId = "food_lunch", note = "Thali", tags = listOf("office"),
            date = "2026-12-09", split = SplitForm(people = listOf("rahul")),
        )
        val next = AddAnother.next(f, "20:15")
        assertEquals(EntryType.INCOME, next.type)
        assertEquals("2026-12-09", next.date)
        assertEquals("upi", next.accountId)
        assertEquals("", next.amountText)
        assertNull(next.categoryId)
        assertNull(next.subcategoryId)
        assertEquals("", next.note)
        assertEquals(emptyList<String>(), next.tags)
        assertNull(next.split)
    }

    @Test fun aTransferKeepsBothAccounts() {
        val t = EntryForm(type = EntryType.TRANSFER, amountText = "500", accountId = "upi", toAccountId = "cash", date = "2026-12-12")
        assertEquals("cash", AddAnother.next(t, null).toAccountId)
        assertNull(AddAnother.next(expense("1").copy(toAccountId = "cash"), null).toAccountId)
    }

    @Test fun theLineCountsTheEntries() {
        val names = mapOf("food" to "Food", "food_lunch" to "Lunch")
        assertEquals("Lunch", AddAnother.name(expense("220").copy(subcategoryId = "food_lunch"), names))
        assertEquals("Food", AddAnother.name(expense("220"), names))
        assertEquals("Saved Lunch ₹220 · 3 added", AddAnother.line("Lunch", 22_000, 3))
        assertEquals("Saved Chai ₹12.50 · 1 added", AddAnother.line("Chai", 1_250, 1))
    }
}
