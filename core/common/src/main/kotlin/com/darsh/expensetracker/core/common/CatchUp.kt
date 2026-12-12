package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Catch up missed days (spec 13.7): recent days with nothing you added yourself. Plain rules, tested without a phone.
 * Entries made by recurring rules, subscriptions, SIPs and income sources don't count: they happen on their own.
 */
object CatchUp {
    /** How far back to look: the last 7 days, never today. */
    const val DAYS = 7L
    /** Up to this many days, the line names them ("Tue and Wed"); more, it counts them. */
    const val NAMED = 3

    /**
     * The missed days, oldest first. [handDays]: days with an entry you added yourself. [checked]: days marked
     * "All done" or answered "Nothing to add" on a daily reminder. Days before [firstDate] (your first entry) never count.
     */
    fun missed(today: LocalDate, firstDate: LocalDate?, handDays: Set<LocalDate>, checked: Set<LocalDate>): List<LocalDate> {
        if (firstDate == null) return emptyList()
        return (DAYS downTo 1).map { today.minusDays(it) }
            .filter { !it.isBefore(firstDate) && it !in handDays && it !in checked }
    }

    /** "Nothing added on Tue and Wed.", or "Nothing added on 5 of the last 7 days." Null when nothing is missed. */
    fun line(missed: List<LocalDate>): String? = when {
        missed.isEmpty() -> null
        missed.size > NAMED -> "Nothing added on ${missed.size} of the last $DAYS days."
        else -> "Nothing added on " + names(missed.map(::chip)) + "."
    }

    /** A day's chip: "Tue". The last 7 days never share a weekday. */
    fun chip(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH))

    private fun names(n: List<String>): String = if (n.size == 1) n[0] else n.dropLast(1).joinToString(", ") + " and " + n.last()

    /** The checked days as saved: "2026-12-08,2026-12-09". Only the last 7 days are kept. */
    fun encode(days: Set<LocalDate>, today: LocalDate): String =
        days.filter { !it.isBefore(today.minusDays(DAYS)) }.sorted().joinToString(",")

    fun decode(text: String): Set<LocalDate> =
        text.split(',').mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }.toSet()
}
