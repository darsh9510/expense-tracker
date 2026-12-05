package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.HistoryLine
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.PersonHistory
import org.junit.Assert.assertEquals
import org.junit.Test

/** The person screen rules from specs/v0.3/3.7-person-balance.md that need no database. */
class PersonHistoryTest {
    private fun line(id: String, paise: Long, kind: LedgerKind = LedgerKind.SPLIT, what: String? = null, type: String? = "EXPENSE") =
        HistoryLine(id, paise, kind, "2026-12-05", "t$id", what, null, type)

    @Test fun runningBalancesAreRightAtEveryLineNewestFirst() {
        val items = PersonHistory.items(
            listOf(
                line("1", 400_00, what = "Dinner at Toit"),
                line("2", -300_00, what = "Cab"),
                line("3", 2_000_00, LedgerKind.LOAN, type = "DEBT"),
                line("4", -850_00, LedgerKind.SETTLEMENT, type = "DEBT"),
            ),
        )
        assertEquals(listOf("4", "3", "2", "1"), items.map { it.line.id })
        assertEquals(listOf(1_250_00L, 2_100_00L, 100_00L, 400_00L), items.map { it.runningPaise })
        assertEquals(listOf("Settle up", "Loan", "Cab", "Dinner at Toit"), items.map { it.title })
    }

    @Test fun refundsAndBillsWithoutANoteGetAClearTitle() {
        assertEquals("Refund · Dinner", PersonHistory.titleOf(line("1", -100_00, what = "Dinner", type = "REFUND")))
        assertEquals("Shared bill", PersonHistory.titleOf(line("1", 100_00)))
    }

    @Test fun headlines() {
        assertEquals("Rahul owes you ₹1,250", PersonHistory.headline("Rahul", 1_250_00))
        assertEquals("You owe Rahul ₹300", PersonHistory.headline("Rahul", -300_00))
        assertEquals("All settled", PersonHistory.headline("Rahul", 0))
        assertEquals("+₹400", PersonHistory.amountText(400_00))
        assertEquals("−₹300", PersonHistory.amountText(-300_00))
    }
}
