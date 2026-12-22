package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 17.2: rolling numbers end on the exact amount. */
class CountUpTest {
    @Test fun endsExactly() {
        assertEquals(1_234_56L, CountUp.at(0, 1_234_56, 1f))
        assertEquals(-450_00L, CountUp.at(200_00, -450_00, 1f))
        assertEquals(99L, CountUp.at(1_000_000_00, 99, 1.2f))
    }

    @Test fun startsWhereItWas() {
        assertEquals(500_00L, CountUp.at(500_00, 100_00, 0f))
    }

    @Test fun halfWayIsHalfWay() {
        assertEquals(300_00L, CountUp.at(500_00, 100_00, 0.5f))
        assertEquals(0L, CountUp.at(200_00, -200_00, 0.5f))
    }

    @Test fun shownTextAfterTheRollIsTheExactAmount() {
        assertEquals("₹1,23,456.50", Money.formatList(CountUp.at(0, 1_23_456_50, 1f)))
        assertEquals("−₹450", Money.formatList(CountUp.at(100_00, -450_00, 1f)))
    }
}
