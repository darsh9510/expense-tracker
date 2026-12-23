package com.darsh.expensetracker.feature.ai.domain

import java.time.LocalDate
import java.time.YearMonth

/** When the automatic review of last month is written (spec 8.3). Pure, so tested without a phone. */
object MonthlyRules {
    /** Tried on the 1st and, if it didn't work (offline, signed out, AI busy), each day up to the 7th. */
    const val LAST_TRY_DAY = 7

    /** The month to review today, or null when it's past the 7th day of the month (which may start on payday, spec 18.1). */
    fun monthToReview(today: LocalDate): YearMonth? =
        if (com.darsh.expensetracker.core.common.PayMonth.dayNumber(today) <= LAST_TRY_DAY) com.darsh.expensetracker.core.common.PayMonth.of(today).minusMonths(1) else null
}
