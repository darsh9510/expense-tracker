package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.YearMonth

/** Spec 13.1: how entries move one account, and the balance line. */
class AccountMoneyTest {

    @Test fun expensesAndTransfersOutGoDown() {
        assertEquals(-500L, AccountMoney.change("EXPENSE", null, 500, false))
        assertEquals(-500L, AccountMoney.change("TRANSFER", null, 500, false))
    }

    @Test fun incomeRefundsAndTransfersInGoUp() {
        assertEquals(500L, AccountMoney.change("INCOME", null, 500, false))
        assertEquals(500L, AccountMoney.change("REFUND", null, 500, false))
        assertEquals(500L, AccountMoney.change("TRANSFER", null, 500, true))
    }

    @Test fun debtsAndBalanceFixesFollowTheirDirection() {
        assertEquals(300L, AccountMoney.change("DEBT", "IN", 300, false))
        assertEquals(-300L, AccountMoney.change("DEBT", "OUT", 300, false))
        assertEquals(300L, AccountMoney.change("ADJUSTMENT", "IN", 300, false))
        assertEquals(-300L, AccountMoney.change("ADJUSTMENT", "OUT", 300, false))
    }

    @Test fun inAndOutAddUpToTheChange() {
        val io = AccountMoney.inOut(listOf(1000, -200, -300, 50))
        assertEquals(1050L, io.inPaise)
        assertEquals(500L, io.outPaise)
        assertEquals(550L, io.netPaise)
    }

    @Test fun twelveMonthsEndWithThisOne() {
        val months = AccountMoney.lastMonths(YearMonth.of(2026, 12))
        assertEquals(12, months.size)
        assertEquals(YearMonth.of(2026, 1), months.first())
        assertEquals(YearMonth.of(2026, 12), months.last())
    }

    @Test fun closingBalancesWorkBackFromToday() {
        val months = listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12))
        val changes = mapOf(YearMonth.of(2026, 11) to 2000L, YearMonth.of(2026, 12) to -500L, YearMonth.of(2027, 1) to 999L)
        assertEquals(listOf(8500L, 10500L, 10000L), AccountMoney.closingBalances(10000, changes, months))
    }
}
