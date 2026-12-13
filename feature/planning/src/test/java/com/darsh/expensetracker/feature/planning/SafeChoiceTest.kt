package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.AccountSafe
import com.darsh.expensetracker.feature.planning.domain.SafeChoice
import com.darsh.expensetracker.feature.planning.domain.SafeToSpend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 15.1 checks. */
class SafeChoiceTest {
    private val hdfc = AccountSafe("h", "HDFC", 20_000_00, 5_000_00)
    private val cash = AccountSafe("c", "Cash", 2_000_00, 0)
    private val sbi = AccountSafe("s", "SBI", 9_000_00, 0)
    // ₹31,000 in accounts, ₹4,000 owed on cards, ₹5,000 of bills, ₹1,000 of goals.
    private val s = SafeToSpend(31_000_00, 4_000_00, emptyList(), 1_000_00, 10, listOf(hdfc, sbi, cash))

    @Test fun allAccountsIsTodaysTotal() {
        val c = SafeChoice.chosen(s, emptySet())
        assertTrue(c.all)
        assertEquals(s.totalPaise, c.totalPaise)
        assertNull(SafeChoice.names(c))
    }

    @Test fun someAccountsAddUpOnlyTheirOwnAmounts() {
        val c = SafeChoice.chosen(s, setOf("h", "c"))
        assertFalse(c.all)
        assertEquals(17_000_00, c.totalPaise)
        assertEquals(22_000_00, c.moneyPaise)
        assertEquals(5_000_00, c.cardsAndBillsPaise)
        assertEquals("HDFC, Cash", SafeChoice.names(c))
    }

    @Test fun tickingTogglesAndTheLastOffIsAllAccounts() {
        val one = SafeChoice.toggle(emptySet(), "h")
        assertEquals(setOf("h"), one)
        assertTrue(SafeChoice.chosen(s, SafeChoice.toggle(one, "h")).all)
    }

    @Test fun accountsNoLongerThereDropOut() {
        assertTrue(SafeChoice.chosen(s, setOf("gone")).all)
        assertEquals(setOf("h"), SafeChoice.inForce(s, setOf("h", "gone")))
        assertEquals(setOf("c", "h"), SafeChoice.decode(SafeChoice.encode(setOf("h", "c"))))
    }

    @Test fun longNamesBecomeACount() {
        val long = s.copy(accounts = listOf(AccountSafe("a", "Salary account", 1, 0), AccountSafe("b", "Savings account", 1, 0)))
        assertEquals("2 accounts", SafeChoice.names(SafeChoice.chosen(long, setOf("a", "b"))))
    }
}
