package com.darsh.expensetracker.core.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * The app's month (spec 18.1). With the start day 1 it is the calendar month. With another start day, say the 25th,
 * a month runs from the 25th to the 24th. A start day from the 2nd to the 15th names the month after the one it
 * starts in; the 16th to the 28th after the one it ends in, so the name is the month holding most of its days.
 *
 * Every function takes the start day, defaulting to the one chosen in Settings ([day]), which the app sets at start.
 */
object PayMonth {
    const val FIRST_DAY = 1
    const val LAST_DAY = 28
    private const val NAMED_BY_START_UNTIL = 15

    private val _day = MutableStateFlow(FIRST_DAY)

    /** The start day chosen in Settings. Screens follow it, so a change shows at once. */
    val day: StateFlow<Int> = _day

    fun setDay(day: Int) { _day.value = valid(day) }

    fun valid(day: Int): Int = day.coerceIn(FIRST_DAY, LAST_DAY)

    /** Which month [date] belongs to. */
    fun of(date: LocalDate, day: Int = _day.value): YearMonth {
        val d = valid(day)
        if (d == FIRST_DAY) return YearMonth.from(date)
        val startMonth = if (date.dayOfMonth >= d) YearMonth.from(date) else YearMonth.from(date).minusMonths(1)
        return if (d <= NAMED_BY_START_UNTIL) startMonth else startMonth.plusMonths(1)
    }

    /** The month [today] is in. */
    fun now(today: LocalDate = LocalDate.now(), day: Int = _day.value): YearMonth = of(today, day)

    /** The first day of [month]. */
    fun start(month: YearMonth, day: Int = _day.value): LocalDate {
        val d = valid(day)
        return when {
            d == FIRST_DAY -> month.atDay(1)
            d <= NAMED_BY_START_UNTIL -> month.atDay(d)
            else -> month.minusMonths(1).atDay(d)
        }
    }

    /** The last day of [month]. */
    fun end(month: YearMonth, day: Int = _day.value): LocalDate = start(month.plusMonths(1), day).minusDays(1)

    /** First and last day of [month], as "yyyy-MM-dd". */
    fun range(month: YearMonth, day: Int = _day.value): Pair<String, String> = start(month, day).toString() to end(month, day).toString()

    /** How many days [month] has. */
    fun length(month: YearMonth, day: Int = _day.value): Int = (ChronoUnit.DAYS.between(start(month, day), end(month, day)) + 1).toInt()

    /** Which day of its month [date] is, from 1. */
    fun dayNumber(date: LocalDate, day: Int = _day.value): Int = (ChronoUnit.DAYS.between(start(of(date, day), day), date) + 1).toInt()

    /** Days from [today] to the end of its month, today included. */
    fun daysLeft(today: LocalDate, day: Int = _day.value): Int = length(of(today, day), day) - dayNumber(today, day) + 1

    /** "25 Nov – 24 Dec" under the month's name, or null for calendar months, which need no dates. */
    fun dates(month: YearMonth, day: Int = _day.value): String? {
        if (valid(day) == FIRST_DAY) return null
        return start(month, day).format(SHORT) + " – " + end(month, day).format(SHORT)
    }

    /** "1st (calendar month)", "25th" for the Settings row. */
    fun dayLabel(day: Int): String {
        val d = valid(day)
        val suffix = if (d in 11..13) "th" else when (d % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
        return "$d$suffix" + if (d == FIRST_DAY) " (calendar month)" else ""
    }

    private val SHORT = DateTimeFormatter.ofPattern("d MMM")
}
