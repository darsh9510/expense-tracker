package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.Goal
import com.darsh.expensetracker.feature.planning.domain.Goals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The checks of spec 6.2 that need no phone. */
class GoalsTest {
    private val today = LocalDate.of(2026, 12, 5)
    private fun goal(target: Long, saved: Long, date: LocalDate?, plan: Long? = null, status: String = Goals.ACTIVE, added: Long = 0) =
        Goal("g", "Laptop", target, date, plan, "Shopping", "#2196F3", status, saved, added)

    @Test fun suggestedPlanCountsThisMonthAndTheTargetMonth() {
        // ₹60,000 left over December to May (6 months) = ₹10,000 a month.
        assertEquals(10_000_00L, Goals.suggestedPlan(70_000_00, 10_000_00, LocalDate.of(2027, 5, 31), today))
        assertEquals("₹10,000 a month gets you there by May 2027", Goals.suggestionText(10_000_00, LocalDate.of(2027, 5, 31), today))
    }

    @Test fun suggestedPlanRoundsUpToTheRupee() {
        // ₹50,000 over 7 months = ₹7,142.86, rounded up to ₹7,143.
        assertEquals(7_143_00L, Goals.suggestedPlan(60_000_00, 10_000_00, LocalDate.of(2027, 6, 30), today))
    }

    @Test fun noSuggestionWhenOverdueOrNoDate() {
        assertNull(Goals.suggestedPlan(60_000_00, 0, LocalDate.of(2026, 11, 30), today))
        assertNull(Goals.suggestedPlan(60_000_00, 0, null, today))
        assertEquals("Overdue", Goals.statusText(goal(60_000_00, 0, LocalDate.of(2026, 11, 30)), today))
    }

    @Test fun takingBackMoreThanSavedIsRefused() {
        assertTrue(Goals.canTakeBack(500_00, 1_500_00))
        assertFalse(Goals.canTakeBack(2_000_00, 1_500_00))
        assertFalse(Goals.canTakeBack(0, 1_500_00))
    }

    @Test fun reachingTheTargetMarksDone() {
        val g = goal(10_000_00, 9_000_00, null)
        assertEquals(Goals.ACTIVE, Goals.statusAfter(g, 9_999_00))
        assertEquals(Goals.DONE, Goals.statusAfter(g, 10_000_00))
    }

    @Test fun overTheTargetShowsFull() {
        val g = goal(10_000_00, 12_000_00, null, status = Goals.DONE)
        assertEquals(100, g.percent)
        assertEquals(1f, g.fraction)
    }

    @Test fun onTrackOrBehind() {
        val may = LocalDate.of(2027, 5, 31)
        assertEquals("On track for May 2027", Goals.statusText(goal(70_000_00, 10_000_00, may, plan = 10_000_00), today))
        assertEquals("Behind: ₹10,000 a month gets you there by May 2027", Goals.statusText(goal(70_000_00, 10_000_00, may, plan = 5_000_00), today))
    }

    @Test fun planLeftThisMonth() {
        assertEquals(2_000_00L, Goals.planLeftThisMonth(goal(70_000_00, 0, null, plan = 3_000_00, added = 1_000_00)))
        assertEquals(0L, Goals.planLeftThisMonth(goal(70_000_00, 0, null, plan = 3_000_00, added = 4_000_00)))
        assertEquals(0L, Goals.planLeftThisMonth(goal(70_000_00, 0, null, plan = 3_000_00, status = Goals.DONE)))
    }

    @Test fun timeToReachAtTheMonthlyPlan() {
        // ₹60,000 left at ₹5,000 a month: December 2026 to November 2027.
        assertEquals("At ₹5,000 a month: 12 months, around November 2027", Goals.timeToReachText(goal(70_000_00, 10_000_00, null, plan = 5_000_00), today))
        // This month's ₹5,000 already added: 11 more months, still November 2027.
        assertEquals("At ₹5,000 a month: 11 months, around November 2027", Goals.timeToReachText(goal(70_000_00, 15_000_00, null, plan = 5_000_00, added = 5_000_00), today))
        // Only this month's plan is left.
        assertEquals("At ₹5,000 a month: this month", Goals.timeToReachText(goal(70_000_00, 66_000_00, null, plan = 5_000_00), today))
    }

    @Test fun timeToReachWithoutAPlan() {
        assertEquals("Add a monthly plan to see when you'll reach it", Goals.timeToReachText(goal(70_000_00, 0, null), today))
        // With a date the suggestion already says when: no extra line.
        assertNull(Goals.timeToReachText(goal(70_000_00, 0, LocalDate.of(2027, 5, 31)), today))
        assertNull(Goals.timeToReachText(goal(70_000_00, 70_000_00, null, plan = 5_000_00), today))
        assertNull(Goals.timeToReachText(goal(70_000_00, 0, null, plan = 5_000_00, status = Goals.CANCELLED), today))
    }
}
