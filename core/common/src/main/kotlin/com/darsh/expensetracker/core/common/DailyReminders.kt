package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * The three daily log reminders (spec 9.3). Plain rules, so they can be tested without a phone.
 * A reminder shows only if nothing was added by hand since the reminder before it (see [since]).
 */
object DailyReminders {
    data class Slot(val number: Int, val time: LocalTime, val enabled: Boolean) {
        val name: String get() = NAMES[number - 1]
    }

    val NAMES = listOf("Afternoon", "Evening", "Night")
    val DEFAULTS = listOf(LocalTime.of(13, 30), LocalTime.of(18, 30), LocalTime.of(21, 30))

    /** What to do now: which reminder to show (if any), and which reminders count as done for today. */
    data class Decision(val show: Slot?, val doneToday: List<Int>, val since: Long?)

    /** Times must be in order and at least an hour apart. Null when they are fine. */
    fun problem(slots: List<Slot>): String? {
        val ok = slots.zipWithNext().all { (a, b) -> !b.time.isBefore(a.time.plusHours(1)) && b.time.isAfter(a.time) }
        return if (ok) null else "Times must be in order (afternoon, evening, night) and at least an hour apart."
    }

    /**
     * The start of what [slot] asks about, in epoch ms (D-41). Entries added in the hour after the previous
     * reminder answer that one, so they don't keep this one quiet: lunch logged at 2 PM after the 1:30 PM
     * reminder still lets the 6:30 PM one ask. "Nothing to add" tapped after the previous reminder counts
     * from the moment it was tapped. The first reminder of the day counts from midnight.
     */
    fun since(slot: Slot, slots: List<Slot>, day: LocalDate, loggedUntil: Long, zone: ZoneId): Long {
        val previous = slots.filter { it.enabled && it.time.isBefore(slot.time) }.maxByOrNull { it.time }
            ?: return maxOf(day.atStartOfDay(zone).toInstant().toEpochMilli(), loggedUntil)
        val previousAt = day.atTime(previous.time).atZone(zone).toInstant().toEpochMilli()
        return if (loggedUntil > previousAt) loggedUntil else previousAt + ANSWER_WINDOW_MS
    }

    /** How long after a reminder an entry counts as the answer to it. */
    const val ANSWER_WINDOW_MS = 60 * 60 * 1000L

    /**
     * Run at [now]. The latest reminder that is on, whose time has come today and that hasn't come round
     * today, is the one considered; any earlier ones missed while the phone slept are skipped.
     * [lastDay] is the day each reminder last came round, by number. [lastAddedByHand] is the newest
     * entry you added yourself (epoch ms), or null.
     */
    fun decide(
        now: LocalDateTime,
        slots: List<Slot>,
        lastDay: Map<Int, LocalDate?>,
        loggedUntil: Long,
        lastAddedByHand: Long?,
        zone: ZoneId,
    ): Decision {
        val today = now.toLocalDate()
        val due = slots.filter { it.enabled && !it.time.isAfter(now.toLocalTime()) && lastDay[it.number] != today }
        val slot = due.maxByOrNull { it.time } ?: return Decision(null, emptyList(), null)
        val from = since(slot, slots, today, loggedUntil, zone)
        val quiet = lastAddedByHand != null && lastAddedByHand >= from
        return Decision(if (quiet) null else slot, due.map { it.number }, from)
    }

    /** When to check next: the next time any reminder that is on comes round, or null if all are off. */
    fun next(now: LocalDateTime, slots: List<Slot>): LocalDateTime? =
        slots.filter { it.enabled }.map { s ->
            val today = now.toLocalDate().atTime(s.time)
            if (today.isAfter(now)) today else today.plusDays(1)
        }.minOrNull()

    /** "Anything to log since 1:30 PM?", or "Anything to log today?" for the first reminder of the day. */
    fun message(slot: Slot, slots: List<Slot>, h24: Boolean = ClockStyle.is24Hour): String {
        val previous = slots.filter { it.enabled && it.time.isBefore(slot.time) }.maxByOrNull { it.time }
            ?: return "Anything to log today?"
        return "Anything to log since ${ClockStyle.time(previous.time, h24)}?"
    }

    /** What a reminder says (spec 12.3). [locked] is all that shows on the lock screen. */
    data class Note(val title: String, val text: String, val locked: String = LOCKED)

    const val LOCKED = "Anything new to log?"
    const val HIDDEN = "₹ •••••"

    /** The question changes a little, so reminders don't all read the same (spec 12.3). */
    val QUESTIONS = listOf("Anything new since then?", "Missed anything since then?", "Anything else to add since then?")

    /** Picked by the day and the reminder, so two reminders on the same day never match. */
    fun question(slot: Slot, day: LocalDate): String = QUESTIONS[(day.dayOfYear + slot.number) % QUESTIONS.size]

    /**
     * The reminder's words (spec 12.3): today's [spentPaise] and [receivedPaise], and when you last added
     * something by hand ([lastAdded], null if never). [hide] follows the widget's Hide amounts.
     */
    fun note(
        slot: Slot,
        slots: List<Slot>,
        spentPaise: Long,
        receivedPaise: Long,
        lastAdded: LocalDateTime?,
        now: LocalDateTime,
        hide: Boolean = false,
        h24: Boolean = ClockStyle.is24Hour,
    ): Note {
        if (lastAdded == null) return Note("Log your spending", "Add your first expense to start.")
        val today = now.toLocalDate()
        val last = slots.filter { it.enabled }.maxByOrNull { it.time }?.number == slot.number
        if (last && spentPaise <= 0L) return Note("No spending logged today", "A no-spend day, or something to add?")
        val whenText = "Last entry " + lastEntry(lastAdded, today, h24) + "."
        if (lastAdded.toLocalDate().isBefore(today)) return Note("Nothing logged today yet", "$whenText Spent anything today?")
        val money = { p: Long -> if (hide) HIDDEN else Money.formatList(p) }
        return Note("Today: spent ${money(spentPaise)} · received ${money(receivedPaise)}", "$whenText ${question(slot, today)}")
    }

    /** "at 4:15 PM", "yesterday at 9:12 PM" or "on 9 Dec at 8:30 PM". */
    fun lastEntry(at: LocalDateTime, today: LocalDate, h24: Boolean = ClockStyle.is24Hour): String {
        val time = ClockStyle.time(at.toLocalTime(), h24)
        return when (at.toLocalDate()) {
            today -> "at $time"
            today.minusDays(1) -> "yesterday at $time"
            else -> "on ${at.dayOfMonth} ${at.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.ENGLISH)} at $time"
        }
    }
}
