package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.HistoryLine
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.PersonHistory
import com.darsh.expensetracker.feature.splits.domain.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The reminder rules from specs/v0.3/3.9-whatsapp.md that need no database. */
class ReminderTest {
    private val dinner = HistoryLine("1", 400_00, LedgerKind.SPLIT, "2026-12-02", "t1", "Dinner at Toit", null, "EXPENSE", "Food")
    private val cab = HistoryLine("2", 300_00, LedgerKind.SPLIT, "2026-12-04", "t2", "Cab to airport", null, "EXPENSE", "Transport")
    private fun paid(paise: Long, date: String = "2026-12-05") = HistoryLine("p$paise", -paise, LedgerKind.SETTLEMENT, date, "s", null, null, "DEBT")

    @Test fun eachOpenEntryIsListedWithItsDateDescriptionCategoryAndShare() {
        val text = Reminder.message("Rahul", Reminder.open(listOf(dinner, cab)))
        assertEquals(
            "Hi Rahul, here's what's pending between us:\n\n" +
                "• 2 Dec · Dinner at Toit (Food) · your share ₹400\n" +
                "• 4 Dec · Cab to airport (Transport) · your share ₹300\n\n" +
                "Total you owe: ₹700\n\n" +
                "Sent from my expense tracker.",
            text,
        )
    }

    @Test fun aPartPaymentIsTakenOffTheOldestEntryFirst() {
        val open = Reminder.open(listOf(dinner, cab, paid(200_00)))
        assertEquals(listOf(200_00L, 0L), open.map { it.paidPaise })
        assertEquals(500_00L, open.sumOf { it.leftPaise })
        assertEquals("• 2 Dec · Dinner at Toit (Food) · your share ₹400 (₹200 paid)", Reminder.message("Rahul", open).lines()[2])
    }

    @Test fun fullyPaidEntriesDropOffAndTheTotalMatchesTheBalance() {
        val lines = listOf(dinner, cab, paid(450_00))
        val open = Reminder.open(lines)
        assertEquals(listOf("2"), open.map { it.line.id })
        assertEquals(lines.sumOf { it.amountPaise }, open.sumOf { it.leftPaise })
        assertEquals("Total you owe: ₹250", Reminder.message("Rahul", open).lines()[4])
    }

    @Test fun loansAndEventsReadNaturally() {
        val loan = HistoryLine("3", 2_000_00, LedgerKind.LOAN, "2026-12-03", "t3", "For his bike repair", null, "DEBT")
        val text = Reminder.message("Amit", Reminder.open(listOf(loan)), eventName = "Goa trip")
        assertEquals("Hi Amit, here's what's pending between us for Goa trip:", text.lines()[0])
        assertEquals("• 3 Dec · Loan · For his bike repair · lent ₹2,000", text.lines()[2])
    }

    @Test fun theSubcategoryIsNamedToo() {
        val cab = HistoryLine("4", 48_00, LedgerKind.SPLIT, "2026-12-01", "t4", "Transport", null, "EXPENSE", "Transport", subcategoryName = "Cab")
        val dinner = HistoryLine("5", 70_00, LedgerKind.SPLIT, "2026-12-02", "t5", "Dinner at Toit", null, "EXPENSE", "Food", subcategoryName = "Restaurants")
        val text = Reminder.message("Yatharth", Reminder.open(listOf(cab, dinner)))
        assertEquals("• 1 Dec · Transport › Cab · your share ₹48", text.lines()[2])
        assertEquals("• 2 Dec · Dinner at Toit (Food › Restaurants) · your share ₹70", text.lines()[3])
        assertEquals(listOf("Dinner at Toit", "Transport › Cab"), PersonHistory.items(listOf(cab, dinner)).map { it.title })
    }

    @Test fun whatsappNumbers() {
        assertEquals("919876543210", Reminder.whatsappNumber("+919876543210"))
        assertNull(Reminder.whatsappNumber(null))
    }
}
