package com.darsh.expensetracker.core.common

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Which notification channel a reminder uses, so each kind can be muted on its own in Android settings (spec 4.1). */
enum class ReminderChannel(val id: String, val title: String) {
    CARD_PAYMENTS("card_payments", "Card payments"),
    SUBSCRIPTIONS("subscriptions", "Subscriptions"),
    BUDGETS("budgets", "Budgets"),
    SIPS("sips", "SIPs"),
    AI_REVIEWS("ai_reviews", "AI reviews"),
    PEOPLE("people", "People"),
}

/** What a notification says, the app screen a tap opens (an AppShell route, or null for Home), and its buttons. */
data class Notice(
    val channel: ReminderChannel,
    val title: String,
    val text: String,
    val openRoute: String? = null,
    val actions: List<NoticeAction> = emptyList(),
)

/**
 * A button on a notification. It opens the app on [route], or with [inBackground] does [route] without opening the
 * app (such as "Later" on a chase reminder, spec 14.4).
 */
data class NoticeAction(val label: String, val route: String, val inBackground: Boolean = false)

/**
 * One reminder a feature wants: [key] names it inside its [kind] (for example "card id:due"),
 * and [fireAt] is when it should show. A source lists only the current occurrence of each reminder.
 */
data class PlannedReminder(val kind: String, val key: String, val fireAt: Long, val notice: Notice)

/** A feature that has reminders: cards, subscriptions, income. Each is asked for its reminders every time the job runs. */
interface ReminderSource {
    suspend fun planned(now: Long, zone: ZoneId): List<PlannedReminder>
}

/**
 * Work the 9 AM job does before reminders, such as adding subscription renewals (spec 4.4).
 * Returns notices to show about what it did ("Netflix ₹649 added"). Must be safe to run twice.
 */
interface DailyTask {
    suspend fun run(now: Long, zone: ZoneId): List<Notice>
}

/** A saved `reminders` row, without the shared columns. */
data class ReminderRow(
    val id: String,
    val kind: String,
    val key: String,
    val nextFireAt: Long,
    val lastFiredAt: Long?,
    val enabled: Boolean,
)

/** The reminder rules of spec 4.1. Pure, so they are tested without a phone. */
object Reminders {
    /** Reminders show at 9 AM. */
    val FIRE_TIME: LocalTime = LocalTime.of(9, 0)

    /** 9 AM on [date], in milliseconds. */
    fun fireAt(date: LocalDate, zone: ZoneId): Long = date.atTime(FIRE_TIME).atZone(zone).toInstant().toEpochMilli()

    /** How long until the next 9 AM after [now], so the job can be booked for then. */
    fun delayToNextRun(now: Long, zone: ZoneId): Long {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val todayAt = fireAt(today, zone)
        val next = if (todayAt > now) todayAt else fireAt(today.plusDays(1), zone)
        return next - now
    }

    /** Due when its time has come and it hasn't shown since that time. Shows once, however many days were missed. */
    fun isDue(fireAt: Long, lastFiredAt: Long?, now: Long): Boolean =
        fireAt <= now && (lastFiredAt == null || lastFiredAt < fireAt)

    data class Run(val toShow: List<PlannedReminder>, val upserts: List<ReminderRow>)

    /**
     * Matches what the sources want with the saved rows: works out which to show now, and the rows to save.
     * A saved reminder no source wants any more (a card archived, a subscription cancelled) is turned off.
     */
    fun run(saved: List<ReminderRow>, planned: List<PlannedReminder>, now: Long, newId: () -> String): Run {
        val byKey = saved.associateBy { it.kind to it.key }
        val toShow = mutableListOf<PlannedReminder>()
        val upserts = mutableListOf<ReminderRow>()
        val wanted = mutableSetOf<Pair<String, String>>()
        planned.forEach { p ->
            val k = p.kind to p.key
            if (!wanted.add(k)) return@forEach
            val old = byKey[k]
            val due = isDue(p.fireAt, old?.lastFiredAt, now)
            if (due) toShow += p
            val row = ReminderRow(
                id = old?.id ?: newId(),
                kind = p.kind,
                key = p.key,
                nextFireAt = p.fireAt,
                lastFiredAt = if (due) now else old?.lastFiredAt,
                enabled = true,
            )
            if (row != old) upserts += row
        }
        saved.filter { it.enabled && (it.kind to it.key) !in wanted }.forEach { upserts += it.copy(enabled = false) }
        return Run(toShow, upserts)
    }
}
