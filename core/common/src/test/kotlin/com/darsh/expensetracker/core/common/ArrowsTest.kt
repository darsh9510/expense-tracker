package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 17.3: an arrow or a word with every red or green figure. */
class ArrowsTest {
    @Test fun arrowsPointTheRightWay() {
        assertEquals(Arrows.Dir.UP, Arrows.of(1_200_00))
        assertEquals(Arrows.Dir.DOWN, Arrows.of(-1))
        assertEquals(Arrows.Dir.NONE, Arrows.of(0))
    }

    @Test fun vsLastMonthArrowMatchesItsWord() {
        val more = VsLastMonth.line(5_000_00, 3_000_00)
        assertEquals(Arrows.Dir.UP, Arrows.of(more.way))
        assert(more.text.contains("more"))
        val less = VsLastMonth.line(1_000_00, 3_000_00)
        assertEquals(Arrows.Dir.DOWN, Arrows.of(less.way))
        assert(less.text.contains("less"))
        assertEquals(Arrows.Dir.NONE, Arrows.of(VsLastMonth.line(3_000_00, 3_000_00).way))
    }

    @Test fun spokenNames() {
        assertEquals("up", Arrows.spoken(Arrows.Dir.UP))
        assertEquals("down", Arrows.spoken(Arrows.Dir.DOWN))
        assertNull(Arrows.spoken(Arrows.Dir.NONE))
    }

    @Test fun budgetsSayOverOrLeft() {
        assertEquals("₹300 over", Arrows.budgetWord(-300_00))
        assertEquals("₹2,100 left", Arrows.budgetWord(2_100_00))
        assertEquals("₹0 left", Arrows.budgetWord(0))
    }

    @Test fun balancesBelowZeroSayOwed() {
        assertEquals("₹1,200 owed", Arrows.balance(-1_200_00))
        assertEquals("₹4,500", Arrows.balance(4_500_00))
    }
}
