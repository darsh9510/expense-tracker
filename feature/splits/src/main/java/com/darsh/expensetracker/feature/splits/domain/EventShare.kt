package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One bill as the shared summary needs it. [paidByName] null means you paid. */
data class ShareBill(val label: String, val categoryName: String?, val amountPaise: Long, val paidByName: String?)

/**
 * The whole event as one WhatsApp message (spec 14.5): the title, the total, each bill, everyone's share, and who owes
 * whom between you and each person. Blank lines between the parts. Amounts always show: you're choosing to share them.
 */
object EventShare {
    /** Over this many bills, they're summed by category so the message stays readable. */
    const val MAX_BILLS = 30

    private val DAY_MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.UK)

    /** "12 to 15 Dec", "28 Dec to 2 Jan", "12 Dec", or null without dates. */
    fun dates(start: String?, end: String?): String? {
        val s = start?.let(LocalDate::parse) ?: return null
        val e = end?.let(LocalDate::parse)?.takeIf { it != s } ?: return s.format(DAY_MONTH)
        return if (s.month == e.month && s.year == e.year) "${s.dayOfMonth} to ${e.format(DAY_MONTH)}" else "${s.format(DAY_MONTH)} to ${e.format(DAY_MONTH)}"
    }

    /** "Hotel · ₹12,000 · paid by you", or summed by category when there are many: "Food · 14 bills · ₹6,200". */
    fun billLines(bills: List<ShareBill>): List<String> =
        if (bills.size <= MAX_BILLS) {
            bills.map { b -> b.label + " · " + Money.formatList(b.amountPaise) + " · paid by " + (b.paidByName ?: "you") }
        } else {
            bills.groupBy { it.categoryName ?: "Other" }.entries
                .sortedByDescending { (_, list) -> list.sumOf { it.amountPaise } }
                .map { (name, list) -> name + " · " + list.size + (if (list.size == 1) " bill" else " bills") + " · " + Money.formatList(list.sumOf { it.amountPaise }) }
        }

    /** "Rahul owes you ₹4,150", "You owe Priya ₹300" or "Arjun is settled". */
    fun owesLine(name: String, balancePaise: Long): String = when {
        balancePaise > 0 -> "$name owes you ${Money.formatList(balancePaise)}"
        balancePaise < 0 -> "You owe $name ${Money.formatList(-balancePaise)}"
        else -> "$name is settled"
    }

    fun message(event: EventItem, summary: EventSummary, bills: List<ShareBill>): String {
        val title = listOfNotNull(event.name, dates(event.startDate, event.endDate)).joinToString(" · ")
        val shares = summary.people.map { it.name + " " + Money.formatList(it.sharePaise) } + ("You " + Money.formatList(summary.mySharePaise))
        val parts = listOf(
            listOf(title),
            listOf("Total: " + Money.formatList(summary.totalPaise)),
            billLines(bills),
            listOf("Shares: " + shares.joinToString(" · ")),
            summary.people.map { owesLine(it.name, it.balancePaise) },
        ).filter { it.isNotEmpty() }
        return parts.joinToString("\n\n") { it.joinToString("\n") }
    }
}
