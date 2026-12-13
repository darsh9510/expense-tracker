package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A person as a chase reminder sees them. [balancePaise] is positive when they owe you. */
data class ChasePerson(val id: String, val name: String, val balancePaise: Long, val isArchived: Boolean)

/**
 * "Remind me to chase" (spec 14.4): a day to nudge you about someone who owes you. The days are kept in one synced
 * setting as "personId=2026-12-19;personId=…", one per person, and shown through the reminder system of spec 4.1.
 */
object ChaseReminders {
    /** The `reminders` kind, so a reminder never shows twice. */
    const val KIND = "PERSON_CHASE"

    /** The quick choices on a person's page, in days from today. */
    val CHIPS = listOf(3L, 7L, 14L)

    /** "Later" on the notification moves it this many days on. */
    const val LATER_DAYS = 3L

    /** The person's page opens on a tap: "person:<id>". */
    const val ROUTE_PERSON = "person"

    /** The WhatsApp reminder screen for them (spec 3.9): "remind:<id>:". */
    const val ROUTE_REMIND = "remind"

    /** "Later" on the notification, done in the background: "chase_later:<id>". */
    const val ROUTE_LATER = "chase_later"

    private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.UK)

    fun decode(text: String): Map<String, LocalDate> =
        text.split(';').mapNotNull { part ->
            val id = part.substringBefore('=', "").trim()
            val day = runCatching { LocalDate.parse(part.substringAfter('=').trim()) }.getOrNull()
            if (id.isEmpty() || day == null) null else id to day
        }.toMap()

    fun encode(days: Map<String, LocalDate>): String =
        days.entries.sortedBy { it.key }.joinToString(";") { "${it.key}=${it.value}" }

    /** [days] with [personId]'s reminder set to [day], replacing any earlier one. */
    fun set(days: Map<String, LocalDate>, personId: String, day: LocalDate): Map<String, LocalDate> = days + (personId to day)

    fun remove(days: Map<String, LocalDate>, personId: String): Map<String, LocalDate> = days - personId

    /** "Later": again in 3 days from today. */
    fun later(days: Map<String, LocalDate>, personId: String, today: LocalDate): Map<String, LocalDate> =
        set(days, personId, today.plusDays(LATER_DAYS))

    /** "Reminder on Sat, 19 Dec". */
    fun line(day: LocalDate): String = "Reminder on " + day.format(DAY)

    /** The day to show on a person's page: only one still to come (today included). */
    fun shown(days: Map<String, LocalDate>, personId: String, today: LocalDate): LocalDate? = days[personId]?.takeIf { it >= today }

    /** The reminders that still count: dropped once they've settled up, been archived or removed (spec 14.4). */
    fun kept(days: Map<String, LocalDate>, people: List<ChasePerson>): Map<String, LocalDate> {
        val owing = people.filter { it.balancePaise > 0 && !it.isArchived }.map { it.id }.toSet()
        return days.filterKeys { it in owing }
    }

    /** One reminder per person who still owes you, at 9 AM on their day, saying what they owe then. */
    fun plan(days: Map<String, LocalDate>, people: List<ChasePerson>, zone: ZoneId): List<PlannedReminder> {
        val byId = people.associateBy { it.id }
        return kept(days, people).mapNotNull { (id, day) ->
            val p = byId[id] ?: return@mapNotNull null
            PlannedReminder(
                KIND, "$id:$day", Reminders.fireAt(day, zone),
                Notice(
                    ReminderChannel.PEOPLE, "Chase ${p.name}", "Owes you " + Money.formatList(p.balancePaise), "$ROUTE_PERSON:$id",
                    listOf(NoticeAction("WhatsApp", "$ROUTE_REMIND:$id:"), NoticeAction("Later", "$ROUTE_LATER:$id", inBackground = true)),
                ),
            )
        }
    }
}
