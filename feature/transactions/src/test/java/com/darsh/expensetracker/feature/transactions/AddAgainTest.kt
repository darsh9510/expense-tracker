package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitMethod
import com.darsh.expensetracker.feature.transactions.domain.AddAgain
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 12.7 checks: Add again fills a new form from an entry, dated now. */
class AddAgainTest {
    private val lunch = EntryForm(
        type = EntryType.EXPENSE, amountText = "240", categoryId = "food", subcategoryId = "food_lunch", accountId = "upi",
        date = "2026-12-01", time = "13:10", note = "Thali", tags = listOf("office"),
        split = SplitForm(method = SplitMethod.SHARES, people = listOf("rahul"), inputs = mapOf("rahul" to "2"), eventId = "goa"),
    )
    private val accounts = setOf("upi", "cash")
    private val categories = setOf("food", "food_lunch")

    @Test fun copiesEverythingButTheDate() {
        val f = AddAgain.form(lunch, "2026-12-12", "19:45", accounts, categories, activeEventIds = setOf("goa"))
        assertEquals(lunch.copy(date = "2026-12-12", time = "19:45"), f)
    }

    @Test fun anArchivedEventIsLeftOut() {
        val f = AddAgain.form(lunch, "2026-12-12", "19:45", accounts, categories, activeEventIds = emptySet())
        assertNull(f.split!!.eventId)
        assertEquals(listOf("rahul"), f.split!!.people)
        assertEquals(SplitMethod.SHARES, f.split!!.method)
    }

    @Test fun anArchivedAccountIsLeftEmpty() {
        val f = AddAgain.form(lunch, "2026-12-12", null, setOf("cash"), categories, emptySet())
        assertNull(f.accountId)
        assertEquals("food", f.categoryId)
    }

    @Test fun anArchivedCategoryClearsTheSubcategoryToo() {
        val f = AddAgain.form(lunch, "2026-12-12", null, accounts, setOf("food_lunch"), emptySet())
        assertNull(f.categoryId)
        assertNull(f.subcategoryId)
    }

    @Test fun aTransferKeepsBothAccounts() {
        val t = EntryForm(type = EntryType.TRANSFER, amountText = "5000", accountId = "upi", toAccountId = "cash", date = "2026-11-02")
        val f = AddAgain.form(t, "2026-12-12", "09:00", accounts, categories, emptySet())
        assertEquals("upi", f.accountId)
        assertEquals("cash", f.toAccountId)
    }

    @Test fun refundsAndTrashedEntriesCantBeAddedAgain() {
        assertFalse(AddAgain.allowed(EntryType.REFUND, inTrash = false))
        assertFalse(AddAgain.allowed(EntryType.EXPENSE, inTrash = true))
        assertTrue(AddAgain.allowed(EntryType.EXPENSE, inTrash = false))
        assertTrue(AddAgain.allowed(EntryType.INCOME, inTrash = false))
        assertTrue(AddAgain.allowed(EntryType.TRANSFER, inTrash = false))
    }
}
