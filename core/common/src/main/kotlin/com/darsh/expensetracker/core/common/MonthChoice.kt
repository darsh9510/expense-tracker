package com.darsh.expensetracker.core.common

import java.time.YearMonth
import kotlin.math.abs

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

/** Swiping between months on Entries (spec 12.9). */
object MonthSwipe {
    /** The oldest month the wheels offer. */
    fun oldest(now: YearMonth): YearMonth = YearMonth.of(now.year - MonthChoice.YEARS_BACK, 1)

    /** A drag counts as a swipe only when it moves clearly more sideways than up or down. */
    fun isSideways(dx: Float, dy: Float, slop: Float): Boolean = abs(dx) > slop && abs(dx) > 2 * abs(dy)

    /**
     * The month a finished swipe goes to, or null when it bounces back: too short, or past this month or the oldest.
     * A finger moving right ([dragPx] above 0) goes to the month before.
     */
    fun target(month: YearMonth, dragPx: Float, thresholdPx: Float, now: YearMonth): YearMonth? = when {
        dragPx >= thresholdPx -> month.minusMonths(1).takeIf { !it.isBefore(oldest(now)) }
        dragPx <= -thresholdPx -> month.plusMonths(1).takeIf { !it.isAfter(now) }
        else -> null
    }

    /** Whether there is a month that way, so the list can show it won't go further. */
    fun canGo(month: YearMonth, back: Boolean, now: YearMonth): Boolean =
        if (back) month.isAfter(oldest(now)) else month.isBefore(now)
}
