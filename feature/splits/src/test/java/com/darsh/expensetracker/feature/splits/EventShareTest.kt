package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.EventPerson
import com.darsh.expensetracker.feature.splits.domain.EventShare
import com.darsh.expensetracker.feature.splits.domain.EventSummary
import com.darsh.expensetracker.feature.splits.domain.ShareBill
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The checks of spec 14.5 that need no phone. */
class EventShareTest {
    private val goa = EventItem("e1", "Goa trip", "2026-12-12", "2026-12-15", null, false)

    @Test fun aThreePersonEventAddsUp() {
        val bills = listOf(
            ShareBill("Hotel", "Stay", 1_200_000, null),
            ShareBill("Dinner", "Food", 600_000, "Rahul"),
            ShareBill("Cab", "Travel", 660_000, null),
        )
        val people = listOf(
            EventPerson("p1", "Priya", 615_000, -30_000),
            EventPerson("p2", "Rahul", 615_000, 415_000),
            EventPerson("p3", "Arjun", 615_000, 0),
        )
        val summary = EventSummary(2_460_000, 615_000, people)
        // The shares add up to the total.
        assertEquals(summary.totalPaise, people.sumOf { it.sharePaise } + summary.mySharePaise)
        val text = EventShare.message(goa, summary, bills)
        assertEquals(
            """
            Goa trip · 12 to 15 Dec

            Total: ₹24,600

            Hotel · ₹12,000 · paid by you
            Dinner · ₹6,000 · paid by Rahul
            Cab · ₹6,600 · paid by you

            Shares: Priya ₹6,150 · Rahul ₹6,150 · Arjun ₹6,150 · You ₹6,150

            You owe Priya ₹300
            Rahul owes you ₹4,150
            Arjun is settled
            """.trimIndent(),
            text,
        )
    }

    @Test fun overThirtyBillsAreGroupedByCategory() {
        val bills = List(14) { ShareBill("Lunch $it", "Food", 44_300, null) } + List(17) { ShareBill("Auto $it", "Travel", 10_000, "Rahul") } +
            ShareBill("Gift", null, 50_000, null)
        val lines = EventShare.billLines(bills)
        assertEquals(listOf("Food · 14 bills · ₹6,202", "Travel · 17 bills · ₹1,700", "Other · 1 bill · ₹500"), lines)
        assertTrue(EventShare.billLines(bills.take(30)).size == 30)
    }

    @Test fun datesRead() {
        assertEquals("12 to 15 Dec", EventShare.dates("2026-12-12", "2026-12-15"))
        assertEquals("28 Dec to 2 Jan", EventShare.dates("2026-12-28", "2027-01-02"))
        assertEquals("12 Dec", EventShare.dates("2026-12-12", null))
        assertEquals(null, EventShare.dates(null, null))
    }
}
