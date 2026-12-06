package com.darsh.expensetracker.feature.ai.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Spec 8.4: the periods a review can cover, each compared with the one just before. */
class AiPeriodsTest {
    private val today = LocalDate.of(2026, 12, 6)
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun lastMonthIsTheWholeMonthAgainstTheOneBefore() {
        val s = AiPeriods.scope(AiPeriodChoice.LAST_MONTH, today)
        assertEquals(d("2026-11-01") to d("2026-11-30"), s.start to s.end)
        assertEquals(d("2026-10-01") to d("2026-10-31"), s.previousStart to s.previousEnd)
        assertEquals("November 2026", s.label)
    }

    @Test fun thisMonthSoFarAgainstTheSameDaysOfLastMonth() {
        val s = AiPeriods.scope(AiPeriodChoice.THIS_MONTH, today)
        assertEquals(d("2026-12-01") to today, s.start to s.end)
        assertEquals(d("2026-11-01") to d("2026-11-06"), s.previousStart to s.previousEnd)
        // On 31 March the month before ends on 28 February.
        val march = AiPeriods.scope(AiPeriodChoice.THIS_MONTH, d("2027-03-31"))
        assertEquals(d("2027-02-28"), march.previousEnd)
    }

    @Test fun lastThreeMonthsAndThisYear() {
        val q = AiPeriods.scope(AiPeriodChoice.LAST_3_MONTHS, today)
        assertEquals(d("2026-09-01") to d("2026-11-30"), q.start to q.end)
        assertEquals(d("2026-06-01") to d("2026-08-31"), q.previousStart to q.previousEnd)
        val y = AiPeriods.scope(AiPeriodChoice.THIS_YEAR, today)
        assertEquals(d("2026-01-01") to today, y.start to y.end)
        assertEquals(d("2025-01-01") to d("2025-12-06"), y.previousStart to y.previousEnd)
    }

    @Test fun customDatesAgainstTheSameNumberOfDaysBefore() {
        val s = AiPeriods.scope(AiPeriodChoice.CUSTOM, today, d("2026-11-10"), d("2026-11-19"))
        assertEquals(d("2026-10-31") to d("2026-11-09"), s.previousStart to s.previousEnd)
        assertEquals("the 10 days before", s.previousLabel)
    }

    @Test fun customLongerThan3YearsIsRefused() {
        assertNull(AiPeriods.customProblem(d("2023-12-07"), d("2026-12-06")))
        assertNotNull(AiPeriods.customProblem(d("2023-12-06"), d("2026-12-06")))
        assertNotNull(AiPeriods.customProblem(d("2026-12-06"), d("2026-12-01")))
    }
}
