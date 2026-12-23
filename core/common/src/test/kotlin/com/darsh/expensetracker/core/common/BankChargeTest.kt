package com.darsh.expensetracker.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 18.4: the Bank charge chip and tag. */
class BankChargeTest {
    @Test fun offeredForExpensesWithoutTheTag() {
        assertTrue(BankCharge.offer(isExpense = true, tags = listOf("Goa trip")))
        assertFalse(BankCharge.offer(isExpense = true, tags = listOf("bank  charge")))
        assertFalse(BankCharge.offer(isExpense = false, tags = emptyList()))
    }

    @Test fun nameIsComparedLikeTags() {
        assertTrue(BankCharge.isTag(" Bank Charge "))
        assertFalse(BankCharge.isTag("Bank charges"))
    }
}
