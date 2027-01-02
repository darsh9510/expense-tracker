package com.darsh.expensetracker.core.common

import java.time.LocalDate

/** What an upcoming item is (spec 6.4). PLANNED is an entry already saved for a later date (spec 21.1). */
enum class UpcomingKind { CARD, SUBSCRIPTION, SIP, RECURRING, PLANNED }

/** Whether money leaves you, comes in, or only moves between your accounts. */
enum class MoneyFlow { OUT, IN, MOVE }

/**
 * Something due on a day in the next 30 days: a card payment, a subscription, a SIP instalment or a recurring entry.
 * [openRoute] is the app screen a tap opens. [icon] is an AppIcon name. [payRoute] is what the row's Paid button
 * opens (spec 14.3), or null for no button (a rule that adds itself, a planned entry).
 */
data class Upcoming(
    val kind: UpcomingKind,
    val refId: String,
    val name: String,
    val date: LocalDate,
    val amountPaise: Long,
    val flow: MoneyFlow,
    val accountId: String?,
    val icon: String,
    val openRoute: String?,
    val payRoute: String? = null,
)

/** The Paid button on Coming up (spec 14.3). */
object UpcomingPay {
    /**
     * Only the soonest date of each bill gets Paid: paying always settles the next one due, so a later week's
     * renewal of the same subscription shows no button until it's next.
     */
    fun firstOnly(items: List<Upcoming>): List<Upcoming> {
        val seen = mutableSetOf<Pair<UpcomingKind, String>>()
        return items.sortedBy { it.date }.let { byDate ->
            val keep = byDate.filter { it.payRoute != null && seen.add(it.kind to it.refId) }.toSet()
            items.map { if (it.payRoute != null && it !in keep) it.copy(payRoute = null) else it }
        }
    }

    /** The date a payment made today is saved with: the due date, or today when paying early. */
    fun paidOn(due: LocalDate, today: LocalDate): LocalDate = if (due < today) due else today
}

/**
 * A feature that has things coming up: cards, subscriptions, SIPs, recurring rules. Each feature works out its own
 * dates with its own rules, and the Plan tab adds them together. Each date between [from] and [to] (both included) is listed.
 */
interface UpcomingSource {
    suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming>
}
