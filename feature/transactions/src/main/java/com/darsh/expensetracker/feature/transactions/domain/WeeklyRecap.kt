package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/**
 * The Sunday evening recap (spec 13.6). Plain rules, so they can be tested without a phone.
 * Weeks run Monday to Sunday. Spending follows Home's rules (D-20): your share, refunds lower it.
 */
object WeeklyRecap {
    val DEFAULT_TIME: LocalTime = LocalTime.of(19, 0)
    const val TITLE = "Your week"
    const val LOCKED = "Your week's recap is ready"
    const val EMPTY = "No entries this week. Anything to add?"

    /** The Monday and Sunday of [day]'s week. */
    fun weekOf(day: LocalDate): Pair<LocalDate, LocalDate> {
        val monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return monday to monday.plusDays(6)
    }

    /** What the notification says. [opensEntries]: a tap opens Entries (an empty week) instead of Reports. */
    data class Note(val title: String, val text: String, val locked: String, val opensEntries: Boolean)

    /**
     * The recap for the week holding [today] (a Sunday). [week] and [lastWeek] are each week's entries,
     * [weekRefunds] and [lastRefunds] the refunds of each week's expenses, whenever they came.
     * [firstDate] is the day of your first ever entry. With [hide], no amounts (Hide amounts, spec 9.2).
     */
    fun note(
        today: LocalDate,
        week: List<EntryRow>,
        weekRefunds: List<EntryRow>,
        lastWeek: List<EntryRow>,
        lastRefunds: List<EntryRow>,
        firstDate: LocalDate?,
        hide: Boolean,
    ): Note {
        if (week.isEmpty()) return Note(TITLE, EMPTY, LOCKED, opensEntries = true)
        if (hide) return Note(TITLE, LOCKED, LOCKED, opensEntries = false)
        val now = EntryList.summary(week, weekRefunds, top = 1)
        val parts = mutableListOf<String>()
        val spent = now.spentPaise.coerceAtLeast(0)
        parts += if (spent == 0L) "This week: nothing spent" else "This week: ${Money.formatList(spent)} spent" + compare(today, spent, lastWeek, lastRefunds, firstDate)
        now.topCategories.firstOrNull()?.let { parts += "Most on ${it.name} (${Money.formatList(it.paise)})" }
        val free = noSpendDays(today, week, firstDate)
        if (free > 0) parts += if (free == 1) "1 no-spend day" else "$free no-spend days"
        return Note(TITLE, parts.joinToString(". ") + ".", LOCKED, opensEntries = false)
    }

    /** ", ₹1,100 less than last week", or "" in your first week (last Monday came before your first entry). */
    private fun compare(today: LocalDate, spent: Long, lastWeek: List<EntryRow>, lastRefunds: List<EntryRow>, firstDate: LocalDate?): String {
        val lastMonday = weekOf(today).first.minusDays(7)
        if (firstDate == null || firstDate.isAfter(lastMonday)) return ""
        val before = EntryList.summary(lastWeek, lastRefunds).spentPaise.coerceAtLeast(0)
        val diff = spent - before
        return when {
            diff == 0L -> ", the same as last week"
            diff < 0 -> ", ${Money.formatList(-diff)} less than last week"
            else -> ", ${Money.formatList(diff)} more than last week"
        }
    }

    /**
     * Finished days of the week with no spending (spec 12.2's rules): never today, never before your first entry.
     * A refund doesn't undo the spending, and only your share above ₹0 counts.
     */
    fun noSpendDays(today: LocalDate, week: List<EntryRow>, firstDate: LocalDate?): Int {
        if (firstDate == null) return 0
        val spentOn = week.filter { it.type == "EXPENSE" && it.mySharePaise > 0 }.map { it.date }.toSet()
        val monday = weekOf(today).first
        return (0L..6L).map { monday.plusDays(it) }
            .count { it.isBefore(today) && !it.isBefore(firstDate) && it.toString() !in spentOn }
    }

    /**
     * Whether the recap should show at [now]: a Sunday, at or after [time], and not shown today ([lastShown]).
     * A phone that was off at the time still gets it later that Sunday, never on Monday.
     */
    fun isDue(now: LocalDateTime, time: LocalTime, lastShown: LocalDate?): Boolean =
        now.dayOfWeek == DayOfWeek.SUNDAY && !now.toLocalTime().isBefore(time) && lastShown != now.toLocalDate()

    /** When to check next: now if it is due, else the next Sunday at [time]. */
    fun next(now: LocalDateTime, time: LocalTime, lastShown: LocalDate?): LocalDateTime {
        if (isDue(now, time, lastShown)) return now
        val today = now.toLocalDate()
        val sunday = if (today.dayOfWeek == DayOfWeek.SUNDAY && now.toLocalTime().isBefore(time)) today
        else today.with(TemporalAdjusters.next(DayOfWeek.SUNDAY))
        return sunday.atTime(time)
    }
}
