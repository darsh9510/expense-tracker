package com.darsh.expensetracker.feature.planning.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.YearMonth

/** Where spending stands against an even pace through the month. */
enum class PaceState { UNDER, ON, AHEAD }

/** The line under a budget bar: the words and whether spending is behind, on or ahead of the tick. */
data class PaceLine(val text: String, val state: PaceState)

/**
 * Budget pace (spec 14.1): where spending would be today if you spent evenly through the month. The tick on the bar
 * sits at today's share of the month; the line under it says how far under or ahead of that you are.
 */
object BudgetPace {
    /** Within this much of the tick counts as "On pace" (₹100). */
    const val ON_PACE_PAISE = 10_000L

    /** Or within this percent of the budget. */
    const val ON_PACE_PERCENT = 3

    /** No pace line before this day of the month, so one early bill doesn't look alarming. */
    const val FIRST_LINE_DAY = 3

    /** Today's share of the month, 0 to 1, where the tick sits. Null for a ₹0 budget (no tick). */
    fun fraction(limitPaise: Long, today: LocalDate): Float? {
        if (limitPaise <= 0) return null
        return com.darsh.expensetracker.core.common.PayMonth.dayNumber(today).toFloat() / com.darsh.expensetracker.core.common.PayMonth.length(com.darsh.expensetracker.core.common.PayMonth.of(today))
    }

    /** What an even pace would have spent by the end of today. */
    fun pacePaise(limitPaise: Long, today: LocalDate): Long {
        if (limitPaise <= 0) return 0
        return limitPaise * com.darsh.expensetracker.core.common.PayMonth.dayNumber(today) / com.darsh.expensetracker.core.common.PayMonth.length(com.darsh.expensetracker.core.common.PayMonth.of(today))
    }

    /**
     * The line under the bar, or null when there is none: before the 3rd, for a ₹0 budget, and once over budget
     * (the bar's "over" text says it then).
     */
    fun line(limitPaise: Long, spentPaise: Long, today: LocalDate): PaceLine? {
        if (limitPaise <= 0 || spentPaise > limitPaise || com.darsh.expensetracker.core.common.PayMonth.dayNumber(today) < FIRST_LINE_DAY) return null
        val gap = spentPaise - pacePaise(limitPaise, today)
        val close = maxOf(ON_PACE_PAISE, limitPaise * ON_PACE_PERCENT / 100)
        return when {
            kotlin.math.abs(gap) <= close -> PaceLine("On pace", PaceState.ON)
            gap < 0 -> PaceLine(Money.formatList(-gap) + " under pace", PaceState.UNDER)
            else -> PaceLine(Money.formatList(gap) + " ahead of pace", PaceState.AHEAD)
        }
    }
}
