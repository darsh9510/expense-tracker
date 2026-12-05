package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.Ledger
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.LedgerLine
import com.darsh.expensetracker.feature.splits.domain.SavedLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The ledger rules from specs/v0.3/3.2-ledger.md that need no database. */
class LedgerTest {
    private fun line(person: String, paise: Long, kind: LedgerKind = LedgerKind.SPLIT) = LedgerLine(person, paise, kind, "2026-12-05")

    @Test fun editingASplitUpdatesTheLinesInsteadOfAddingNewOnes() {
        val saved = listOf(SavedLine("a", line("rahul", 400_00)), SavedLine("b", line("priya", 400_00)))
        val change = Ledger.plan(saved, listOf(line("rahul", 500_00), line("priya", 500_00)))
        assertEquals(listOf("a", "b"), change.update.map { it.id })
        assertEquals(listOf(500_00L, 500_00L), change.update.map { it.line.amountPaise })
        assertTrue(change.insert.isEmpty())
        assertTrue(change.remove.isEmpty())
    }

    @Test fun someoneTakenOutOfTheSplitLosesTheirLine() {
        val saved = listOf(SavedLine("a", line("rahul", 400_00)), SavedLine("b", line("priya", 400_00)))
        val change = Ledger.plan(saved, listOf(line("rahul", 600_00), line("amit", 600_00)))
        assertEquals(listOf("a"), change.update.map { it.id })
        assertEquals(listOf("amit"), change.insert.map { it.personId })
        assertEquals(listOf("b"), change.remove)
    }

    @Test fun unchangedLinesAreLeftAlone() {
        val saved = listOf(SavedLine("a", line("rahul", 400_00)))
        val change = Ledger.plan(saved, listOf(line("rahul", 400_00)))
        assertTrue(change.update.isEmpty() && change.insert.isEmpty() && change.remove.isEmpty())
    }

    @Test fun zeroLinesAreDroppedAndTwoLinesForOnePersonAreJoined() {
        val change = Ledger.plan(emptyList(), listOf(line("rahul", 0), line("priya", 100), line("priya", 250)))
        assertEquals(listOf(line("priya", 350)), change.insert)
    }

    @Test fun aBalanceIsTheSumOfTheLines() {
        assertEquals(150_00L, Ledger.balance(listOf(line("rahul", 400_00), line("rahul", -250_00, LedgerKind.SETTLEMENT))))
    }
}
