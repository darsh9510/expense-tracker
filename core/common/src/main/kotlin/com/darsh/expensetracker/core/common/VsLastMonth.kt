package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.YearMonth

/** "Compared with last month so far" under Spent (spec 13.4). */
object VsLastMonth {
    /** Within this many paise, or [SAME_PERCENT] percent, the two count as about the same. */
    const val SAME_PAISE = 100_00L
    const val SAME_PERCENT = 3

    /** The days of last month to compare with on [today]: the 1st to the same day number, or all of a shorter month. */
    fun lastMonthRange(today: LocalDate): Pair<LocalDate, LocalDate> {
        val last = YearMonth.from(today).minusMonths(1)
        return last.atDay(1) to last.atDay(minOf(today.dayOfMonth, last.lengthOfMonth()))
    }

    enum class Way { LESS, MORE, SAME }

    data class Line(val text: String, val way: Way)

    /** The line for spending [nowPaise] so far against [lastPaise] at this time last month. */
    fun line(nowPaise: Long, lastPaise: Long): Line {
        val d = nowPaise - lastPaise
        val abs = kotlin.math.abs(d)
        return when {
            abs <= SAME_PAISE || abs * 100 <= lastPaise * SAME_PERCENT -> Line("About the same as this time last month", Way.SAME)
            d < 0 -> Line("${Money.formatList(abs)} less than this time last month", Way.LESS)
            else -> Line("${Money.formatList(abs)} more than this time last month", Way.MORE)
        }
    }
}
