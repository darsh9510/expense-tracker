package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 13.2: the balance fix for a wrong balance. */
class BalanceFixTest {

    @Test fun lowerRealBalanceIsAFixOut() {
        assertEquals(BalanceFix.Fix("OUT", 200_00), BalanceFix.of(1_000_00, 800_00))
    }

    @Test fun higherRealBalanceIsAFixIn() {
        assertEquals(BalanceFix.Fix("IN", 1_200_00), BalanceFix.of(1_000_00, 2_200_00))
    }

    @Test fun matchingBalancesNeedNoFix() {
        assertNull(BalanceFix.of(1_000_00, 1_000_00))
        assertEquals("Already matches", BalanceFix.line(null, isCard = false))
    }

    @Test fun onACardYouTypeWhatYouOwe() {
        // The card owes ₹8,000 (stored as -8,000); you really owe ₹7,500.
        val fix = BalanceFix.of(-8_000_00, BalanceFix.realBalance(7_500_00, isCard = true))
        assertEquals(BalanceFix.Fix("IN", 500_00), fix)
        assertEquals("What you owe goes down by ₹500", BalanceFix.line(fix, isCard = true))
        assertEquals(8_000_00L, BalanceFix.shown(-8_000_00, isCard = true))
    }

    @Test fun overOneLakhIsBig() {
        assertTrue(BalanceFix.isBig(BalanceFix.Fix("OUT", 1_00_000_01)))
        assertFalse(BalanceFix.isBig(BalanceFix.Fix("OUT", 1_00_000_00)))
    }

    @Test fun theLineSaysInOrOut() {
        assertEquals("Adds a balance fix of ₹320 out", BalanceFix.line(BalanceFix.Fix("OUT", 320_00), isCard = false))
        assertEquals("Adds a balance fix of ₹1,200 in", BalanceFix.line(BalanceFix.Fix("IN", 1_200_00), isCard = false))
    }
}
