package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money

/** A person you split with or lend to, with where you stand (specs 3.1 and 3.7). */
data class PersonItem(
    val id: String,
    val name: String,
    val phone: String?,
    val note: String?,
    val isArchived: Boolean,
    /** Positive: they owe you. Negative: you owe them. */
    val balancePaise: Long,
    /** Entries that mention them: splits, bills they paid, loans, settle ups. */
    val entryCount: Int,
)

/** The People card on Home (spec 11.2): what others owe you, what you owe, and the three biggest balances. */
data class PeopleHome(val owedToYouPaise: Long, val youOwePaise: Long, val top: List<PersonItem>)

/** The People rules (spec 3.1). */
object People {

    /** The People card on Home (spec 11.2). People who are settled up are left out. */
    fun homeSummary(people: List<PersonItem>): PeopleHome {
        val open = people.filter { it.balancePaise != 0L }
        return PeopleHome(
            owedToYouPaise = open.filter { it.balancePaise > 0 }.sumOf { it.balancePaise },
            youOwePaise = open.filter { it.balancePaise < 0 }.sumOf { -it.balancePaise },
            top = open.sortedByDescending { kotlin.math.abs(it.balancePaise) }.take(3),
        )
    }

    /**
     * A phone number as WhatsApp wants it: "+" and the country code, digits only.
     * A 10 digit Indian number gets +91. Returns null for an empty or unusable number.
     */
    fun normalisePhone(typed: String?): String? {
        if (typed.isNullOrBlank()) return null
        var plus = typed.trim().startsWith("+")
        var digits = typed.filter(Char::isDigit)
        if (!plus && digits.startsWith("00")) {
            plus = true
            digits = digits.drop(2)
        }
        if (!plus && digits.length == 11 && digits.startsWith("0")) digits = digits.drop(1)
        return when {
            plus && digits.length in 8..15 -> "+$digits"
            digits.length == 10 -> "+91$digits"
            digits.length == 12 && digits.startsWith("91") -> "+$digits"
            else -> null
        }
    }

    fun nameError(name: String): String? = when {
        name.isBlank() -> "Enter a name."
        name.trim().length > 40 -> "Keep the name under 40 letters."
        else -> null
    }

    fun phoneError(typed: String): String? =
        if (typed.isBlank() || normalisePhone(typed) != null) null else "That number doesn't look right. Include the country code if it's not Indian."

    /** "You already have a Rahul. Add another?" when the name is taken (allowed, but worth a second look). */
    fun sameNameWarning(name: String, others: List<PersonItem>): String? {
        val clean = name.trim()
        val same = others.firstOrNull { it.name.trim().equals(clean, ignoreCase = true) } ?: return null
        return "You already have a ${same.name.trim()}. Add another?"
    }

    /** Why a person can't be archived, or null. Someone who still owes or is owed stays visible. */
    fun archiveError(p: PersonItem): String? = when {
        p.balancePaise > 0 -> "${p.name} still owes you ${Money.formatList(p.balancePaise)}. Settle up first."
        p.balancePaise < 0 -> "You still owe ${p.name} ${Money.formatList(-p.balancePaise)}. Settle up first."
        else -> null
    }

    /** Only someone with no entries can be deleted; anyone else is archived instead. */
    fun canDelete(p: PersonItem): Boolean = p.entryCount == 0

    /** "Rahul owes you ₹400", "You owe Priya ₹300" or "Settled". */
    fun balanceText(p: PersonItem): String = when {
        p.balancePaise > 0 -> "Owes you ${Money.formatList(p.balancePaise)}"
        p.balancePaise < 0 -> "You owe ${Money.formatList(-p.balancePaise)}"
        else -> "Settled"
    }

    /** People with something open come first, then everyone else, each by name. Archived people are left out. */
    fun ordered(people: List<PersonItem>): List<PersonItem> =
        people.filter { !it.isArchived }.sortedWith(compareBy<PersonItem> { it.balancePaise == 0L }.thenBy { it.name.lowercase() })

    /** The People tab's top line: what you're owed in total, and what you owe. */
    fun totals(people: List<PersonItem>): Pair<Long, Long> =
        people.filter { it.balancePaise > 0 }.sumOf { it.balancePaise } to people.filter { it.balancePaise < 0 }.sumOf { -it.balancePaise }

    /** Which people the list shows after tapping a total. */
    enum class Filter(val label: String) {
        OWED_TO_YOU("Showing people who owe you"),
        YOU_OWE("Showing people you owe");

        companion object {
            /** Tapping the chosen total again clears it. */
            fun toggle(current: Filter?, tapped: Filter): Filter? = if (current == tapped) null else tapped
        }
    }

    fun filtered(people: List<PersonItem>, filter: Filter?): List<PersonItem> = when (filter) {
        null -> people
        Filter.OWED_TO_YOU -> people.filter { it.balancePaise > 0 }
        Filter.YOU_OWE -> people.filter { it.balancePaise < 0 }
    }
}
