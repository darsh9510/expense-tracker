package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Spec 17.1: one short line under each Home card's number. */
class HomeLinesTest {
    private val today = LocalDate.of(2026, 12, 22)

    @Test fun accountsCountAndHidden() {
        assertEquals("1 account", HomeLines.accounts(1, 0))
        assertEquals("5 accounts · 2 hidden", HomeLines.accounts(5, 2))
    }

    @Test fun upcomingNamesTheNextBill() {
        assertEquals("Rent on 1 Jan · 3 more in the next 30 days", HomeLines.upcoming("Rent", LocalDate.of(2027, 1, 1), today, 3, 30))
        assertEquals("Netflix today · nothing else in the next 7 days", HomeLines.upcoming("Netflix", today, today, 0, 7))
        assertEquals("SIP tomorrow · 1 more in the next 30 days", HomeLines.upcoming("SIP", today.plusDays(1), today, 1, 30))
    }

    @Test fun budgetsOnlyNonZeroParts() {
        assertEquals("1 over, 4 on track", HomeLines.budgets(1, 0, 4))
        assertEquals("2 close", HomeLines.budgets(0, 2, 0))
    }

    @Test fun peopleAndGoals() {
        assertEquals("You owe ₹300 · 3 people", HomeLines.people(300_00, 3))
        assertEquals("You owe nobody · 1 person", HomeLines.people(0, 1))
        assertEquals("of ₹50,000 · 2 goals", HomeLines.goals(50_000_00, 2))
    }
}
