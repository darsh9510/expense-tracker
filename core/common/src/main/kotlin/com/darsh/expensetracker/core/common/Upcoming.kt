package com.darsh.expensetracker.core.common

import java.time.LocalDate

/** What an upcoming item is (spec 6.4). */
enum class UpcomingKind { CARD, SUBSCRIPTION, SIP, RECURRING }

/** Whether money leaves you, comes in, or only moves between your accounts. */
enum class MoneyFlow { OUT, IN, MOVE }

/**
 * Something due on a day in the next 30 days: a card payment, a subscription, a SIP instalment or a recurring entry.
 * [openRoute] is the app screen a tap opens. [icon] is an AppIcon name.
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
)

/**
 * A feature that has things coming up: cards, subscriptions, SIPs, recurring rules. Each feature works out its own
 * dates with its own rules, and the Plan tab adds them together. Each date between [from] and [to] (both included) is listed.
 */
interface UpcomingSource {
    suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming>
}
