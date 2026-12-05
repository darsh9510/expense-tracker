package com.darsh.expensetracker.feature.subscriptions.domain

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.PlannedReminder
import com.darsh.expensetracker.core.common.ReminderChannel
import com.darsh.expensetracker.core.common.Reminders
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The reminder before a subscription renews (spec 4.5), so you can cancel it first. */
object SubscriptionReminders {
    const val KIND = "SUBSCRIPTION"
    const val MAX_DAYS = 14
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")

    /** Days before can't reach back past the previous renewal: a weekly one is capped at 6. */
    fun cappedDays(days: Int, cycle: BillingCycle): Int = if (cycle == BillingCycle.WEEKLY) minOf(days, 6) else days

    /** Nothing is planned once the renewal date has passed, or when the reminder is off ([days] null). */
    fun plan(
        id: String,
        name: String,
        amountPaise: Long,
        cycle: BillingCycle,
        nextDue: LocalDate,
        days: Int?,
        today: LocalDate,
        zone: ZoneId,
        route: String,
    ): PlannedReminder? {
        if (days == null || days <= 0 || today > nextDue) return null
        val day = nextDue.minusDays(cappedDays(days, cycle).toLong())
        return PlannedReminder(
            KIND, "$id:before", Reminders.fireAt(day, zone),
            Notice(ReminderChannel.SUBSCRIPTIONS, name, "Renews on " + nextDue.format(dayMonth) + ": " + Money.formatList(amountPaise), route),
        )
    }
}
