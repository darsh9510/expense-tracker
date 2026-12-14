package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.SavedTwice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Spec 15.5 checks that need no database (the lookup itself is checked in EntryRepositoryTest). */
class SavedTwiceTest {
    private val today = LocalDate.of(2026, 12, 14)
    private val form = EntryForm(type = EntryType.EXPENSE, amountText = "450", accountId = "hdfc", date = today.toString())

    @Test fun aNewReadyEntryIsLookedFor() {
        assertEquals(SavedTwice.Key("EXPENSE", 450_00, "hdfc", "2026-12-14"), SavedTwice.keyOf(form, editing = false))
    }

    @Test fun editingOrNotReadyIsNot() {
        assertNull(SavedTwice.keyOf(form, editing = true))
        assertNull(SavedTwice.keyOf(form.copy(amountText = ""), editing = false))
        assertNull(SavedTwice.keyOf(form.copy(accountId = null), editing = false))
    }

    @Test fun theLine() {
        val one = listOf(SavedTwice.Earlier("a", 450_00, "Food", "1:10 PM"))
        assertEquals("Same as ₹450 Food at 1:10 PM today", SavedTwice.line(one, today, today))
        assertEquals("Same as ₹450 Food at 1:10 PM yesterday", SavedTwice.line(one, today.minusDays(1), today))
        assertEquals("Same as 2 entries today", SavedTwice.line(one + one, today, today))
        assertNull(SavedTwice.line(emptyList(), today, today))
    }
}
