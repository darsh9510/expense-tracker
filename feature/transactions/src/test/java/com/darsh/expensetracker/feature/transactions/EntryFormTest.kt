package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks from specs/v0.2/2.4-expense-income.md that need no database. */
class EntryFormTest {
    private val ok = EntryForm(amountText = "250", categoryId = "cat_food", accountId = "cash", date = "2026-12-05")

    private fun message(f: EntryForm) = (f.validate() as EntryForm.Result.Invalid).message

    @Test fun aCompleteFormIsValid() {
        val r = ok.copy(note = "  chai ", tags = listOf("Goa ", "goa", "office")).validate() as EntryForm.Result.Valid
        assertEquals(250_00L, r.amountPaise)
        assertEquals("chai", r.note)
        assertEquals(listOf("Goa", "office"), r.tags)
        assertNull((ok.validate() as EntryForm.Result.Valid).note)
    }

    @Test fun savingWithNoAmountZeroNoCategoryOrNoAccountIsRefusedWithAClearMessage() {
        assertEquals("Enter an amount.", message(ok.copy(amountText = "")))
        assertEquals("The amount must be more than ₹0.", message(ok.copy(amountText = "0")))
        assertEquals("The amount must be more than ₹0.", message(ok.copy(amountText = "0.00")))
        assertEquals("That amount doesn't look right.", message(ok.copy(amountText = "12.345")))
        assertEquals("Pick a category.", message(ok.copy(categoryId = null)))
        assertEquals("Pick an account.", message(ok.copy(accountId = null)))
    }

    @Test fun switchingTypeClearsTheCategory() {
        val f = ok.copy(subcategoryId = "cat_food_snacks").withType(EntryType.INCOME)
        assertNull(f.categoryId)
        assertNull(f.subcategoryId)
        assertEquals(ok, ok.withType(EntryType.EXPENSE))
    }

    @Test fun pickingAnotherCategoryClearsTheSubcategory() {
        val f = ok.copy(subcategoryId = "cat_food_snacks")
        assertEquals("cat_food_snacks", f.withCategory("cat_food").subcategoryId)
        assertNull(f.withCategory("cat_travel").subcategoryId)
    }

    @Test fun tagsAreKeptOnceCaseIgnored() {
        val f = ok.withTag("Goa").withTag(" goa ").withTag("").withTag("office")
        assertEquals(listOf("Goa", "office"), f.tags)
        assertEquals(listOf("office"), f.withoutTag("GOA").tags)
    }

    @Test fun futureDatesAreUpcoming() {
        assertTrue(EntryForm.isUpcoming("2026-12-06", today = "2026-12-05"))
        assertFalse(EntryForm.isUpcoming("2026-12-05", today = "2026-12-05"))
    }

    @Test fun savedAmountsBecomeEditableText() {
        assertEquals("250", EntryForm.amountText(250_00))
        assertEquals("250.5", EntryForm.amountText(250_50))
        assertEquals("250.05", EntryForm.amountText(250_05))
        assertEquals("0.99", EntryForm.amountText(99))
    }

    // Spec 2.5: transfers.
    private val transfer = EntryForm(type = EntryType.TRANSFER, amountText = "5000", accountId = "bank", toAccountId = "card", date = "2026-12-05")

    @Test fun aTransferNeedsNoCategory() {
        assertEquals(5_000_00L, (transfer.validate() as EntryForm.Result.Valid).amountPaise)
    }

    @Test fun fromAndToBeingTheSameIsRefused() {
        assertEquals("From and To must be different accounts.", message(transfer.copy(toAccountId = "bank")))
        assertEquals("Pick the account the money goes to.", message(transfer.copy(toAccountId = null)))
    }

    @Test fun switchingToTransferDropsCategoryAndTagsAndBackDropsTo() {
        val t = ok.copy(tags = listOf("goa")).withType(EntryType.TRANSFER)
        assertNull(t.categoryId)
        assertEquals(emptyList<String>(), t.tags)
        assertNull(transfer.withType(EntryType.EXPENSE).toAccountId)
    }

    // Spec 2.6: refunds.

    @Test fun refundsCantAddUpToMoreThanTheExpense() {
        assertNull(EntryForm.refundError(1_500_00, expensePaise = 1_999_00, already = 499_00))
        assertEquals("Only ₹1,500 of this expense is left to refund.", EntryForm.refundError(1_500_01, 1_999_00, 499_00))
    }

    @Test fun aRefundNeedsOnlyAnAmountAndAnAccount() {
        val r = EntryForm(type = EntryType.REFUND, amountText = "50", accountId = "upi", date = "2026-12-05")
        assertEquals(50_00L, (r.validate() as EntryForm.Result.Valid).amountPaise)
        assertEquals("Pick the account the money came back to.", message(r.copy(accountId = null)))
    }
}
