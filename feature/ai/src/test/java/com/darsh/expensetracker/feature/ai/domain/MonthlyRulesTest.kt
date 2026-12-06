package com.darsh.expensetracker.feature.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 8.3: last month is reviewed from the 1st, tried again each day until the 7th. */
class MonthlyRulesTest {
    @Test fun firstToSeventhReviewsLastMonth() {
        assertEquals(YearMonth.of(2026, 11), MonthlyRules.monthToReview(LocalDate.of(2026, 12, 1)))
        assertEquals(YearMonth.of(2026, 11), MonthlyRules.monthToReview(LocalDate.of(2026, 12, 7)))
        assertEquals(YearMonth.of(2026, 12), MonthlyRules.monthToReview(LocalDate.of(2027, 1, 1)))
    }

    @Test fun afterTheSeventhNothing() {
        assertNull(MonthlyRules.monthToReview(LocalDate.of(2026, 12, 8)))
        assertNull(MonthlyRules.monthToReview(LocalDate.of(2026, 12, 31)))
    }
}
