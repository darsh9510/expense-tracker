package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/**
 * The month wheels on Entries (D-33): tap the month to pick another. They list only months that can be opened,
 * up to [last]: this month, or the month of the furthest planned entry (spec 21.1).
 */
object MonthChoice {
    const val YEARS_BACK = 15
    val monthNames = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")

    /** The last month that can be opened: [furthest]'s month when an entry is planned after this month, else [now]. */
    fun last(furthest: LocalDate?, now: YearMonth): YearMonth = furthest?.let { maxOf(PayMonth.of(it), now) } ?: now

    fun years(last: YearMonth, now: YearMonth = last): List<Int> = ((now.year - YEARS_BACK)..last.year).toList()

    /** The months the wheel lists for [year]: all twelve, or only up to [last] in its year. */
    fun months(year: Int, last: YearMonth): List<String> = if (year < last.year) monthNames else monthNames.take(last.monthValue)

    /** The chosen month, moved back to [last] if it is after it. */
    fun pick(year: Int, monthIndex: Int, last: YearMonth): YearMonth {
        val chosen = YearMonth.of(year, monthIndex + 1)
        return if (chosen.isAfter(last)) last else chosen
    }
}

/** Swiping between months on Entries (spec 12.9). [now] is this month; the swipe goes on to `last` (spec 21.1). */
object MonthSwipe {
    /** The oldest month the wheels offer. */
    fun oldest(now: YearMonth): YearMonth = YearMonth.of(now.year - MonthChoice.YEARS_BACK, 1)

    /** A drag counts as a swipe only when it moves clearly more sideways than up or down. */
    fun isSideways(dx: Float, dy: Float, slop: Float): Boolean = abs(dx) > slop && abs(dx) > 2 * abs(dy)

    /**
     * The month a finished swipe goes to, or null when it bounces back: too short, or past [last] or the oldest.
     * A finger moving right ([dragPx] above 0) goes to the month before.
     */
    fun target(month: YearMonth, dragPx: Float, thresholdPx: Float, now: YearMonth, last: YearMonth = now): YearMonth? = when {
        dragPx >= thresholdPx -> month.minusMonths(1).takeIf { !it.isBefore(oldest(now)) }
        dragPx <= -thresholdPx -> month.plusMonths(1).takeIf { !it.isAfter(last) }
        else -> null
    }

    /** Whether there is a month that way, so the list can show it won't go further. */
    fun canGo(month: YearMonth, back: Boolean, now: YearMonth, last: YearMonth = now): Boolean =
        if (back) month.isAfter(oldest(now)) else month.isBefore(last)
}
