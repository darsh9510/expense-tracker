package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.Planner
import com.darsh.expensetracker.feature.planning.domain.SpendAccount
import com.darsh.expensetracker.feature.planning.domain.YearlyCost
import com.darsh.expensetracker.feature.planning.domain.YearlyCosts
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Spec 18.2: yearly costs, saved monthly. */
class YearlyCostsTest {
    private val insurance = YearlyCost("i", "Car insurance", 24_000_00, LocalDate.of(2027, 3, 10))

    @Test fun aTwelfthRoundedUpToTheRupee() {
        assertEquals(2_000_00L, YearlyCosts.monthlyShare(24_000_00))
        assertEquals(834_00L, YearlyCosts.monthlyShare(10_000_00))
    }

    @Test fun nothingIsPutAsideInTheMonthItsDue() {
        assertEquals(2_000_00L, YearlyCosts.putAsideThisMonth(listOf(insurance), LocalDate.of(2026, 12, 23)))
        assertEquals(0L, YearlyCosts.putAsideThisMonth(listOf(insurance), LocalDate.of(2027, 3, 2)))
    }

    @Test fun safeToSpendLeavesTheShareOut() {
        val today = LocalDate.of(2026, 12, 23)
        val accounts = listOf(SpendAccount("hdfc", "BANK", 50_000_00, true))
        val s = Planner.safeToSpend(today, accounts, emptyList(), 0, YearlyCosts.putAsideThisMonth(listOf(insurance), today))
        assertEquals(2_000_00L, s.yearlyPaise)
        assertEquals(48_000_00L, s.totalPaise)
    }

    @Test fun theCardsWords() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals("Put aside ₹2,000 this month", YearlyCosts.headline(listOf(insurance), today))
        assertEquals("1 yearly cost, next: Car insurance in March", YearlyCosts.line(listOf(insurance), today))
        assertEquals("₹24,000 on 10 Mar 2027 · ₹2,000 a month", YearlyCosts.rowText(insurance, today))
    }
}
