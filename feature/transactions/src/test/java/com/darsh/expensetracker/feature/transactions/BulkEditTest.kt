package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.BulkEdit
import com.darsh.expensetracker.feature.transactions.domain.BulkEdit.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 13.8: what a change to many entries applies to, and what it says. */
class BulkEditTest {
    @Test fun aCategoryAppliesToEntriesOfItsKind() {
        assertTrue(BulkEdit.canSetCategory("EXPENSE", "EXPENSE"))
        assertTrue(BulkEdit.canSetCategory("INCOME", "INCOME"))
        assertFalse(BulkEdit.canSetCategory("INCOME", "EXPENSE"))
        assertFalse(BulkEdit.canSetCategory("TRANSFER", "EXPENSE"))
        assertFalse(BulkEdit.canSetCategory("REFUND", "EXPENSE"))
    }

    @Test fun anAccountSkipsTransfersLoansAndBillsSomeoneElsePaid() {
        assertTrue(BulkEdit.canSetAccount("EXPENSE", paidByOther = false))
        assertTrue(BulkEdit.canSetAccount("REFUND", paidByOther = false))
        assertFalse(BulkEdit.canSetAccount("EXPENSE", paidByOther = true))
        assertFalse(BulkEdit.canSetAccount("TRANSFER", paidByOther = false))
        assertFalse(BulkEdit.canSetAccount("DEBT", paidByOther = false))
        assertFalse(BulkEdit.canSetAccount("ADJUSTMENT", paidByOther = false))
    }

    @Test fun theLineSaysWhatWasLeftAlone() {
        assertEquals("Changed 3. 1 transfer left as it was.", BulkEdit.line(3, listOf(Kind.TRANSFER)))
        assertEquals("Changed 5. 2 transfers left as they were.", BulkEdit.line(5, listOf(Kind.TRANSFER, Kind.TRANSFER)))
        assertEquals(
            "Changed 2. 1 refund and 2 transfers left as they were.",
            BulkEdit.line(2, listOf(Kind.TRANSFER, Kind.REFUND, Kind.TRANSFER)),
        )
        assertEquals("Changed 4.", BulkEdit.line(4, emptyList()))
    }

    @Test fun kindsAndQuestions() {
        assertEquals(Kind.PAID_BY_OTHER, BulkEdit.kindOf("EXPENSE", paidByOther = true))
        assertEquals(Kind.FIX, BulkEdit.kindOf("ADJUSTMENT", paidByOther = false))
        assertEquals("Move 7 entries to Trash?", BulkEdit.trashQuestion(7))
        assertEquals("Move 1 entry to Trash?", BulkEdit.trashQuestion(1))
    }
}
