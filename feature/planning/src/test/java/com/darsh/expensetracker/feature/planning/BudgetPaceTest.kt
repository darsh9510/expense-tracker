package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.BudgetPace
import com.darsh.expensetracker.feature.planning.domain.PaceState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The checks of spec 14.1 that need no phone. */
class BudgetPaceTest {
    private val nov15 = LocalDate.of(2026, 11, 15) // November has 30 days
    private val limit = 1_000_000L // ₹10,000

    @Test fun paceIsHalfOnTheFifteenthOfAThirtyDayMonth() {
        assertEquals(500_000L, BudgetPace.pacePaise(limit, nov15))
        assertEquals(0.5f, BudgetPace.fraction(limit, nov15)!!, 0.0001f)
    }

    @Test fun linesSayUnderAheadOrOnPace() {
        assertEquals("₹1,200 under pace", BudgetPace.line(limit, 380_000, nov15)!!.text)
        assertEquals(PaceState.UNDER, BudgetPace.line(limit, 380_000, nov15)!!.state)
        assertEquals("₹800 ahead of pace", BudgetPace.line(limit, 580_000, nov15)!!.text)
        assertEquals(PaceState.AHEAD, BudgetPace.line(limit, 580_000, nov15)!!.state)
        assertEquals("On pace", BudgetPace.line(limit, 505_000, nov15)!!.text)
    }

    @Test fun noLineBeforeTheThirdOrOnceOver() {
        assertNull(BudgetPace.line(limit, 300_000, LocalDate.of(2026, 11, 1)))
        assertNull(BudgetPace.line(limit, 300_000, LocalDate.of(2026, 11, 2)))
        assertEquals("₹2,000 ahead of pace", BudgetPace.line(limit, 300_000, LocalDate.of(2026, 11, 3))!!.text)
        assertNull(BudgetPace.line(limit, 1_000_001, nov15))
    }

    @Test fun zeroBudgetHasNoTickAndNoLine() {
        assertNull(BudgetPace.fraction(0, nov15))
        assertNull(BudgetPace.line(0, 0, nov15))
    }

    @Test fun tickIsAtTheStartOnTheFirst() {
        assertEquals(1f / 30, BudgetPace.fraction(limit, LocalDate.of(2026, 11, 1))!!, 0.0001f)
    }
}
