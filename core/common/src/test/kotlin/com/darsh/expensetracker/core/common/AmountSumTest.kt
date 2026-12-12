package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 12.8 checks: sums in the amount box. */
class AmountSumTest {
    @Test fun theSpecExamples() {
        assertEquals(19_500L, AmountSum.paise("120+45+30"))
        assertEquals(10_001L, AmountSum.paise("99.99+0.02"))
        assertEquals(10_000L, AmountSum.paise("100-"))
        assertEquals(-3_000L, AmountSum.paise("50-80"))
    }

    @Test fun aPlainAmountReadsAsBefore() {
        assertEquals(25_050L, AmountSum.paise("250.50"))
        assertEquals(Money.parse("1,08,942.5"), AmountSum.paise("1,08,942.5"))
        assertNull(AmountSum.paise(""))
        assertNull(AmountSum.paise("abc"))
    }

    @Test fun theMinusSignWorksToo() {
        assertEquals(15_000L, AmountSum.paise("200−50"))
    }

    @Test fun unreadableSumsAreNull() {
        assertNull(AmountSum.paise("+50"))
        assertNull(AmountSum.paise("50++20"))
        assertNull(AmountSum.paise("10.123+1"))
        assertNull(AmountSum.paise("9999999999+9999999999"))
    }

    @Test fun typingAcceptsOnlyNumbersAndSigns() {
        assertTrue(AmountSum.accepts("120+45+"))
        assertTrue(AmountSum.accepts("120+."))
        assertTrue(AmountSum.accepts("120+4.5"))
        assertFalse(AmountSum.accepts("+120"))
        assertFalse(AmountSum.accepts("120++"))
        assertFalse(AmountSum.accepts("120*2"))
        assertFalse(AmountSum.accepts("1.234"))
    }

    @Test fun theLineUnderTheAmount() {
        assertEquals("120 + 45 + 30 = ₹195", AmountSum.line("120+45+30"))
        assertEquals("1500 − 250.5 = ₹1,249.50", AmountSum.line("1500-250.5"))
        assertEquals("50 − 80 = −₹30", AmountSum.line("50-80"))
        assertNull(AmountSum.line("120"))
        assertNull(AmountSum.line("120+"))
    }

    @Test fun equalsGivesThePlainResult() {
        assertEquals("195", AmountSum.result("120+45+30"))
        assertEquals("100.01", AmountSum.result("99.99+0.02"))
        assertEquals("100.1", AmountSum.result("100+0.10"))
        assertNull(AmountSum.result("50-80"))
    }

    @Test fun commasAreDrawnInEachNumber() {
        assertEquals("1,20,000+45,000", AmountSum.groupTyped("120000+45000").first)
        assertEquals("1,500−250", AmountSum.groupTyped("1500-250").first)
        assertEquals(Money.groupTyped("108942.5").first, AmountSum.groupTyped("108942.5").first)
        val (shown, at) = AmountSum.groupTyped("1500-2")
        assertEquals(shown.length, at[6])
        assertEquals('−', shown[at[4]])
    }
}
