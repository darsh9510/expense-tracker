package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money

/** An event such as "Goa trip" (spec 3.5). Dates are "yyyy-MM-dd" or null. */
data class EventItem(
    val id: String,
    val name: String,
    val startDate: String?,
    val endDate: String?,
    val note: String?,
    val isArchived: Boolean,
)

/** What the event screen shows: totals, each person, and the bills. */
data class EventSummary(
    val totalPaise: Long,
    val mySharePaise: Long,
    val people: List<EventPerson>,
)

data class EventPerson(val personId: String, val name: String, val sharePaise: Long, val balancePaise: Long)

/** The event rules (spec 3.5). */
object Events {

    fun nameError(name: String): String? = when {
        name.isBlank() -> "Give the event a name, such as Goa trip."
        name.trim().length > 40 -> "Keep the name under 40 letters."
        else -> null
    }

    fun datesError(start: String?, end: String?): String? =
        if (start != null && end != null && end < start) "The end date is before the start date." else null

    /** Still going (or not yet started): not archived and not ended before [today]. */
    fun isActive(e: EventItem, today: String): Boolean = !e.isArchived && (e.endDate == null || e.endDate >= today)

    /** Active events first (latest start first), then finished ones; archived events are left out. */
    fun ordered(events: List<EventItem>, today: String): List<EventItem> =
        events.filter { !it.isArchived }.sortedWith(
            compareByDescending<EventItem> { isActive(it, today) }.thenByDescending { it.startDate ?: "" }.thenBy { it.name.lowercase() },
        )

    /** The event a new split on [date] suggests: an unarchived one whose dates include that day. */
    fun suggestFor(date: String, events: List<EventItem>): EventItem? =
        events.filter { !it.isArchived && it.startDate != null && it.startDate <= date && (it.endDate ?: it.startDate) >= date }
            .maxByOrNull { it.startDate!! }

    /** The totals from the event's bills and people. */
    fun summary(bills: List<Pair<Long, Long>>, people: List<EventPerson>): EventSummary =
        EventSummary(bills.sumOf { it.first }, bills.sumOf { it.second }, people)

    /** "Rahul owes you ₹1,250 for Goa trip", "You owe Priya ₹300 for Goa trip", "Settled for Goa trip". */
    fun balanceText(personName: String, balancePaise: Long, eventName: String): String = when {
        balancePaise > 0 -> "$personName owes you ${Money.formatList(balancePaise)} for $eventName"
        balancePaise < 0 -> "You owe $personName ${Money.formatList(-balancePaise)} for $eventName"
        else -> "Settled for $eventName"
    }
}
