package com.darsh.expensetracker.core.common

import java.time.LocalDate

/**
 * The logging streak (spec 17.9): how many days in a row you've kept your log up. A day counts when, on that day,
 * you saved at least one entry yourself, or tapped "Nothing to add" on the daily reminder. What counts is the day you
 * saved it, not the entry's date, so a backdated entry never fills a missed day. No badges and nothing about losing it.
 */
object Streak {
    /** The line shows from this many days. */
    const val SHOW_FROM = 2
    /** How many "Nothing to add" days are kept. */
    const val KEEP_DAYS = 400L

    data class State(val days: Int, val todayDone: Boolean)

    /** Days in a row up to today, or up to yesterday while today isn't logged yet (it still counts until midnight). */
    fun of(today: LocalDate, logged: Set<LocalDate>): State {
        val todayDone = today in logged
        var day = if (todayDone) today else today.minusDays(1)
        var n = 0
        while (day in logged) { n++; day = day.minusDays(1) }
        return State(n, todayDone)
    }

    /** "12 days in a row", with "add today's to keep it" until today is logged. Null below [SHOW_FROM]. */
    fun line(s: State): String? {
        if (s.days < SHOW_FROM) return null
        return "${s.days} days in a row" + if (s.todayDone) "" else " · add today's to keep it"
    }

    /** The "Nothing to add" days as stored text: "2026-12-20,2026-12-21". */
    fun encode(days: Set<LocalDate>, today: LocalDate): String =
        days.filter { !it.isBefore(today.minusDays(KEEP_DAYS)) && !it.isAfter(today) }.sorted().joinToString(",")

    fun decode(text: String): Set<LocalDate> =
        text.split(',').mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }.toSet()
}
