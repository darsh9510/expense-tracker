package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.HistoryLine
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.PendingList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 18.6: what's pending with a person, both ways. */
class PendingTest {
    private var n = 0
    private fun bill(paise: Long, date: String, what: String = "Dinner", type: String = "EXPENSE", event: String? = null) =
        HistoryLine("l${n++}", paise, LedgerKind.SPLIT, date, "t$n", what, event, type, "Food", subcategoryName = "Restaurants")
    private fun loan(paise: Long, date: String) = HistoryLine("l${n++}", paise, LedgerKind.LOAN, date, "t$n", null, null, "DEBT")
    private fun settle(paise: Long, date: String) = HistoryLine("l${n++}", paise, LedgerKind.SETTLEMENT, date, "t$n", null, null, "DEBT")

    @Test fun billsBothWaysAddUpToTheBalance() {
        val lines = listOf(bill(600_00, "2026-12-04", "Dinner at Toit"), bill(-400_00, "2026-12-05", "Movie"), loan(2_000_00, "2026-12-06"))
        val p = PendingList.between(lines)
        assertEquals(2, p.theyOwe.size)
        assertEquals(1, p.youOwe.size)
        assertEquals(lines.sumOf { it.amountPaise }, p.balancePaise)
        assertEquals("4 Dec · Dinner at Toit (Food › Restaurants) · your share ₹600", PendingList.itemText(p.theyOwe[0], theirSide = true))
        assertEquals("5 Dec · Movie (Food › Restaurants) · their share ₹400", PendingList.itemText(p.youOwe[0], theirSide = false))
        assertEquals("6 Dec · Loan · lent ₹2,000", PendingList.itemText(p.theyOwe[1], theirSide = true))
        assertEquals("Overall, Rahul owes you ₹2,200", PendingList.overall("Rahul", p))
    }

    @Test fun paymentsPayOffTheirOwnSideOldestFirst() {
        val lines = listOf(
            bill(600_00, "2026-12-01"), bill(300_00, "2026-12-02"), bill(-500_00, "2026-12-03"), bill(-200_00, "2026-12-04"),
            settle(-700_00, "2026-12-10"), // they paid you
            settle(100_00, "2026-12-11"), // you paid them
        )
        val p = PendingList.between(lines)
        assertEquals(listOf(200_00L), p.theyOwe.map { it.leftPaise })
        assertEquals(100_00L, p.theyOwe.single().paidPaise)
        assertEquals("2 Dec · Dinner (Food › Restaurants) · your share ₹300 (₹100 paid)", PendingList.itemText(p.theyOwe.single(), true))
        assertEquals(listOf(400_00L, 200_00L), p.youOwe.map { it.leftPaise })
        assertEquals(lines.sumOf { it.amountPaise }, p.balancePaise)
        assertEquals("Overall, you owe Rahul ₹400", PendingList.overall("Rahul", p))
    }

    @Test fun refundsCountAsPaymentsOnTheirSide() {
        val p = PendingList.between(listOf(bill(600_00, "2026-12-01"), bill(-200_00, "2026-12-02", type = "REFUND")))
        assertEquals(400_00L, p.theyOwe.single().leftPaise)
        assertTrue(p.youOwe.isEmpty())
    }

    @Test fun moneyLeftOverIsOwedBack() {
        val lines = listOf(bill(-400_00, "2026-12-01"), bill(500_00, "2026-12-02"), settle(1_000_00, "2026-12-05"))
        val p = PendingList.between(lines)
        assertTrue(p.youOwe.isEmpty())
        assertEquals(listOf(500_00L, 600_00L), p.theyOwe.map { it.leftPaise })
        assertEquals("Paid ahead", PendingList.itemText(p.theyOwe[1], true))
        assertEquals(lines.sumOf { it.amountPaise }, p.balancePaise)
    }

    @Test fun onlyPaidAheadAndSettled() {
        val ahead = PendingList.between(listOf(bill(500_00, "2026-12-01"), settle(-700_00, "2026-12-02")))
        assertEquals("Paid ahead ₹200", PendingList.overall("Rahul", ahead))
        val settled = PendingList.between(listOf(bill(500_00, "2026-12-01"), settle(-500_00, "2026-12-02")))
        assertTrue(settled.isEmpty)
        assertNull(PendingList.overall("Rahul", settled))
    }

    @Test fun eventNameFollowsTheDescription() {
        val p = PendingList.between(listOf(bill(300_00, "2026-12-01", "Lunch", event = "Goa trip")))
        assertEquals("1 Dec · Lunch (Food › Restaurants) · Goa trip · your share ₹300", PendingList.itemText(p.theyOwe.single(), true))
    }
}

/** Darsh, 23 Dec 2026: the pending list as rows, and as text to copy. */
class PendingRowsTest {
    private fun bill(id: String, paise: Long, date: String, what: String, event: String? = null) =
        HistoryLine(id, paise, LedgerKind.SPLIT, date, "t$id", what, event, "EXPENSE", "Food")
    private fun settle(id: String, paise: Long, date: String) = HistoryLine(id, paise, LedgerKind.SETTLEMENT, date, "t$id", null, null, "DEBT")

    private val p = PendingList.between(listOf(
        bill("1", 600_00, "2026-12-04", "Dinner at Toit", event = "Goa trip"), bill("2", -400_00, "2026-12-05", "Movie"), settle("3", -200_00, "2026-12-06"),
    ))

    @Test fun rowParts() {
        val item = p.theyOwe.single()
        assertEquals("Dinner at Toit (Food)", PendingList.itemTitle(item))
        assertEquals("your share ₹600 · ₹200 paid · Goa trip", PendingList.itemDetail(item, theirSide = true))
        assertEquals("4" to "Dec", PendingList.itemDay(item))
    }

    @Test fun copyText() {
        assertEquals(
            """
            Pending between me and Rahul

            Rahul owes you:
            • 4 Dec · Dinner at Toit (Food) · your share ₹600 · ₹200 paid · Goa trip: ₹400 left
            Total: ₹400

            You owe Rahul:
            • 5 Dec · Movie (Food) · their share ₹400: ₹400 left
            Total: ₹400
            """.trimIndent(),
            PendingList.copyText("Rahul", p),
        )
    }
}
