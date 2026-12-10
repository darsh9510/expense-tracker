package com.darsh.expensetracker.feature.transactions.domain

import java.time.YearMonth

/**
 * The month wheels on Entries (D-33): tap the month to pick another. Future months can't be picked,
 * because nothing is spent there yet.
 */
object MonthChoice {
    const val YEARS_BACK = 15
    val monthNames = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    fun years(now: YearMonth): List<Int> = ((now.year - YEARS_BACK)..now.year).toList()

    /** The chosen month, moved back to this month if it is in the future. */
    fun pick(year: Int, monthIndex: Int, now: YearMonth): YearMonth {
        val chosen = YearMonth.of(year, monthIndex + 1)
        return if (chosen.isAfter(now)) now else chosen
    }
}
