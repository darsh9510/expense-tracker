package com.darsh.expensetracker.feature.planning.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate

/** One item counted towards 80C. A refund has a negative amount. */
data class TaxItem(val id: String, val isElss: Boolean, val name: String, val date: LocalDate, val paise: Long)

/** The 80C helper rules (spec 6.8). Pure, so they are tested without a phone. */
object Tax80C {
    const val LIMIT_PAISE = 1_50_000_00L

    /** The financial year a day falls in: 1 April to 31 March. 31 March 2027 is in the year that started 1 April 2026. */
    fun yearOf(date: LocalDate): Pair<LocalDate, LocalDate> {
        val startYear = if (date.monthValue >= 4) date.year else date.year - 1
        return LocalDate.of(startYear, 4, 1) to LocalDate.of(startYear + 1, 3, 31)
    }

    /** "FY 2026-27". */
    fun yearLabel(date: LocalDate): String {
        val (start, end) = yearOf(date)
        return "FY " + start.year + "-" + (end.year % 100).toString().padStart(2, '0')
    }

    fun total(items: List<TaxItem>): Long = items.sumOf { it.paise }

    /** "80C this year: ₹62,000 of ₹1,50,000, ₹88,000 left", or "Limit reached" with the extra. */
    fun summary(totalPaise: Long): String = if (totalPaise >= LIMIT_PAISE) {
        "Limit reached: " + Money.formatList(totalPaise) + " of " + Money.formatList(LIMIT_PAISE) +
            (if (totalPaise > LIMIT_PAISE) ", " + Money.formatList(totalPaise - LIMIT_PAISE) + " over" else "")
    } else {
        Money.formatList(totalPaise) + " of " + Money.formatList(LIMIT_PAISE) + ", " + Money.formatList(LIMIT_PAISE - totalPaise) + " left"
    }

    fun fraction(totalPaise: Long): Float = (totalPaise.coerceAtLeast(0).toFloat() / LIMIT_PAISE).coerceIn(0f, 1f)
}
