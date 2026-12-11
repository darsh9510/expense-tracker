package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * An account's balance starts on its opening date, so an entry dated earlier doesn't count in it (spec 10.1).
 * This works out when an entry clashes, and the words the screens show.
 */
object OpeningDates {

    /** The parts of an account this needs. */
    data class Account(val id: String, val name: String, val openingDate: LocalDate, val openingBalancePaise: Long)

    /** An entry dated [entryDate] is before the opening date of each of [accounts]. */
    data class Clash(val entryDate: LocalDate, val accounts: List<Account>) {

        /** The earliest day the entry would count on every account: the latest opening date. */
        val firstCountingDay: LocalDate get() = accounts.maxOf { it.openingDate }

        /** The amber line under the date. */
        val text: String get() = when (accounts.size) {
            1 -> accounts[0].let { a ->
                "Before ${a.name}'s opening date (${long(a.openingDate)}), so it won't count in ${a.name}'s balance or safe to spend."
            }
            else -> "Before the opening dates of " + names(accounts.map { "${it.name} (${long(it.openingDate)})" }) +
                ", so it won't count in their balances or safe to spend."
        }

        /** The button that moves the entry: "Use 5 Dec". */
        val useLabel: String get() = "Use " + short(firstCountingDay)

        /** The button that moves the opening date(s) back: "Count it from 1 Dec". */
        val countFromLabel: String get() = "Count it from " + short(entryDate)

        /** What "Count it from" means, under the line. */
        val countFromNote: String get() = accounts.joinToString(" ") { a ->
            "${a.name}'s opening balance of ${Money.formatList(a.openingBalancePaise)} will apply from ${short(entryDate)}."
        }
    }

    /**
     * The clash for an entry on [entryDate] using [accounts] (its account, and the "to" account of a transfer),
     * or null when it counts on all of them. Missing accounts are skipped. An entry on the opening date counts.
     */
    fun clash(entryDate: LocalDate, accounts: List<Account?>): Clash? {
        val before = accounts.filterNotNull().distinctBy { it.id }.filter { entryDate.isBefore(it.openingDate) }
        return if (before.isEmpty()) null else Clash(entryDate, before)
    }

    /** "4 entries are before this date and won't count", or null for none. */
    fun beforeText(count: Int): String? = when (count) {
        0 -> null
        1 -> "1 entry is before this date and won't count."
        else -> "$count entries are before this date and won't count."
    }

    /** "3 entries before the opening date", for the account screen. */
    fun listTitle(count: Int): String = if (count == 1) "1 entry before the opening date" else "$count entries before the opening date"

    private val LONG = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val SHORT = DateTimeFormatter.ofPattern("d MMM")
    fun long(d: LocalDate): String = d.format(LONG)
    fun short(d: LocalDate): String = d.format(SHORT)

    private fun names(list: List<String>): String =
        if (list.size <= 1) list.joinToString() else list.dropLast(1).joinToString(", ") + " and " + list.last()
}
