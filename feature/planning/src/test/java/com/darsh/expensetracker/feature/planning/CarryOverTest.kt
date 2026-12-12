package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.BudgetLimit
import com.darsh.expensetracker.feature.planning.domain.Budgets
import com.darsh.expensetracker.feature.planning.domain.SpendEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

/** The checks of spec 14.2 that need no phone. */
class CarryOverTest {
    private val oct = YearMonth.of(2026, 10)
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    private fun food(from: String, carry: Boolean, amount: Long = 500_000, id: String = "b-$from") =
        BudgetLimit(id, "food", amount, from, carryOver = carry)

    private fun spend(paise: Long, cat: String = "food") = SpendEntry("EXPENSE", paise, null, cat)

    @Test fun underspendCarriesIn() {
        val s = Budgets.statuses(dec, listOf(food("2026-11", true)), emptyList(), mapOf(nov to listOf(spend(380_000)))).single()
        assertEquals(620_000L, s.limitPaise)
        assertEquals(120_000L, s.carryPaise)
        assertEquals(500_000L, s.plainPaise)
        assertEquals("₹5,000 + ₹1,200 carried = ₹6,200", Budgets.carryText(s))
    }

    @Test fun overspendIsTakenOff() {
        val s = Budgets.statuses(dec, listOf(food("2026-11", true)), emptyList(), mapOf(nov to listOf(spend(580_000)))).single()
        assertEquals(420_000L, s.limitPaise)
        assertEquals("₹5,000 − ₹800 carried = ₹4,200", Budgets.carryText(s))
    }

    @Test fun neverBelowZero() {
        val s = Budgets.statuses(dec, listOf(food("2026-11", true)), emptyList(), mapOf(nov to listOf(spend(1_200_000)))).single()
        assertEquals(0L, s.limitPaise)
        assertEquals("₹5,000 − ₹7,000 carried = ₹0", Budgets.carryText(s))
    }

    @Test fun offIsThePlainAmount() {
        val s = Budgets.statuses(dec, listOf(food("2026-11", false)), emptyList(), mapOf(nov to listOf(spend(380_000)))).single()
        assertEquals(500_000L, s.limitPaise)
        assertNull(Budgets.carryText(s))
    }

    @Test fun itBuildsUp() {
        val rows = listOf(food("2026-10", true))
        val earlier = mapOf(oct to listOf(spend(400_000)), nov to listOf(spend(400_000)))
        assertEquals(700_000L, Budgets.statuses(dec, rows, emptyList(), earlier).single().limitPaise)
        assertEquals(oct, Budgets.carryStart(dec, rows))
    }

    @Test fun firstMonthOnCarriesNothingIn() {
        // Off in November, turned on in December: nothing comes in.
        val rows = listOf(food("2026-11", false), food("2026-12", true))
        val s = Budgets.statuses(dec, rows, emptyList(), mapOf(nov to listOf(spend(100_000)))).single()
        assertEquals(500_000L, s.limitPaise)
        assertEquals(dec, Budgets.carryStart(dec, rows))
    }

    @Test fun turningOffMakesItPlainFromThisMonth() {
        val rows = listOf(food("2026-10", true), food("2026-12", false))
        val earlier = mapOf(oct to listOf(spend(400_000)), nov to listOf(spend(400_000)))
        assertEquals(500_000L, Budgets.statuses(dec, rows, emptyList(), earlier).single().limitPaise)
        // November still had its carry.
        assertEquals(600_000L, Budgets.statuses(nov, rows, emptyList(), earlier).single().limitPaise)
    }

    @Test fun amountChangeKeepsTheCarry() {
        val rows = listOf(food("2026-11", true), food("2026-12", true, amount = 800_000))
        val s = Budgets.statuses(dec, rows, emptyList(), mapOf(nov to listOf(spend(380_000)))).single()
        assertEquals(120_000L, s.carryPaise)
        assertEquals(920_000L, s.limitPaise)
    }

    @Test fun allSpendingCarriesTheSame() {
        val all = BudgetLimit("all", null, 2_000_000, "2026-11", carryOver = true)
        val s = Budgets.statuses(dec, listOf(all), emptyList(), mapOf(nov to listOf(spend(500_000), spend(500_000, cat = "travel")))).single()
        assertEquals(3_000_000L, s.limitPaise)
    }
}
