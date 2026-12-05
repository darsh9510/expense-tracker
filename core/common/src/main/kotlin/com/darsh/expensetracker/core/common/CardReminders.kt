package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The card due reminder of spec 4.3: a few days before the due date, and again on the day if still unpaid. */
object CardReminders {
    const val KIND = "CARD_DUE"
    const val MAX_DAYS = 10
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")

    /**
     * The reminders for one card today. [daysBefore] null means the reminder is off.
     * Nothing is planned once the bill is paid, or after its due date has passed.
     */
    fun plan(
        accountId: String,
        cardName: String,
        status: CardStatus,
        daysBefore: Int?,
        today: LocalDate,
        zone: ZoneId,
    ): List<PlannedReminder> {
        val statement = status.lastStatement ?: return emptyList()
        val due = status.dueDate ?: return emptyList()
        if (daysBefore == null || status.isPaid || today > due) return emptyList()
        val route = "card:$accountId"
        val list = mutableListOf<PlannedReminder>()
        if (daysBefore > 0) {
            val day = maxOf(due.minusDays(daysBefore.toLong()), statement)
            list += PlannedReminder(
                KIND, "$accountId:before", Reminders.fireAt(day, zone),
                Notice(ReminderChannel.CARD_PAYMENTS, cardName, Money.formatList(status.billedLeft) + " due on " + due.format(dayMonth), route),
            )
        }
        list += PlannedReminder(
            KIND, "$accountId:due", Reminders.fireAt(due, zone),
            Notice(ReminderChannel.CARD_PAYMENTS, cardName, Money.formatList(status.billedLeft) + " due today", route),
        )
        return list
    }
}
