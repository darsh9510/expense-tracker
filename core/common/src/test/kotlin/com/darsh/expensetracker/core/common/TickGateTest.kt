package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 12.1: a fast fling asks for no more than one tick every 40 ms. */
class TickGateTest {
    @Test fun firstTickAlwaysPasses() = assertTrue(TickGate().allow(0))

    @Test fun ticksCloserThan40msAreHeldBack() {
        val gate = TickGate()
        assertTrue(gate.allow(1_000))
        assertFalse(gate.allow(1_010))
        assertFalse(gate.allow(1_039))
        assertTrue(gate.allow(1_040))
    }

    @Test fun fiveSlowStepsGiveFiveTicks() {
        val gate = TickGate()
        assertEquals(5, (0 until 5).count { gate.allow(it * 100L) })
    }

    @Test fun aFastFlingOfFiftyStepsInOneSecondGivesAtMostTwentyFive() {
        val gate = TickGate()
        val passed = (0 until 50).count { gate.allow(it * 20L) }
        assertTrue(passed <= 25)
    }
}
