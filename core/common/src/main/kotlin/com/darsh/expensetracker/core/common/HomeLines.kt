package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The short line under each Home card's main number (spec 17.1). Home shows one number and one line per card; the
 * full list opens in a bottom sheet.
 */
object HomeLines {
    private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM")

    /** "1 account", "3 accounts". */
    fun count(n: Int, one: String, many: String): String = "$n " + if (n == 1) one else many

    /** "5 accounts", or "5 accounts · 2 hidden" when the Home editor hides some. */
    fun accounts(shown: Int, hidden: Int): String =
        count(shown, "account", "accounts") + if (hidden > 0) " · $hidden hidden" else ""

    /** "Rent on 1 Jan · 3 more in the next 30 days". [today] and [tomorrow] read as words. */
    fun upcoming(name: String, date: LocalDate, today: LocalDate, more: Int, days: Int): String {
        val day = when (date) {
            today -> "today"
            today.plusDays(1) -> "tomorrow"
            else -> "on " + date.format(DAY_MONTH)
        }
        val rest = if (more == 0) "nothing else in the next $days days" else "$more more in the next $days days"
        return "$name $day · $rest"
    }

    /** "1 over, 2 close, 4 on track". Only the parts that aren't zero. */
    fun budgets(over: Int, close: Int, onTrack: Int): String =
        listOfNotNull(
            "$over over".takeIf { over > 0 },
            "$close close".takeIf { close > 0 },
            "$onTrack on track".takeIf { onTrack > 0 },
        ).joinToString(", ")

    /** "You owe ₹300 · 3 people". [people] counts the people with a balance. */
    fun people(youOwePaise: Long, people: Int): String =
        (if (youOwePaise > 0) "You owe " + Money.formatList(youOwePaise) else "You owe nobody") +
            " · " + count(people, "person", "people")

    /** "of ₹50,000 · 2 goals". */
    fun goals(targetPaise: Long, goals: Int): String = "of " + Money.formatList(targetPaise) + " · " + count(goals, "goal", "goals")
}
