package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * One open item on a person's page (spec 18.6): a bill or loan with what was owed on it and what has been paid off.
 * [line] is null for money paid ahead, which has no entry of its own.
 */
data class PendingItem(val line: HistoryLine?, val owedPaise: Long, val paidPaise: Long = 0) {
    val leftPaise: Long get() = owedPaise - paidPaise
}

/** What's pending both ways with one person. [balancePaise] is theirs minus yours: positive when they owe you. */
data class Pending(val theyOwe: List<PendingItem>, val youOwe: List<PendingItem>) {
    val theyOwePaise: Long get() = theyOwe.sumOf { it.leftPaise }
    val youOwePaise: Long get() = youOwe.sumOf { it.leftPaise }
    val balancePaise: Long get() = theyOwePaise - youOwePaise
    val isEmpty: Boolean get() = theyOwe.isEmpty() && youOwe.isEmpty()
}

/**
 * What's pending with a person, item by item, both ways (spec 18.6). Plain Kotlin, tested without a phone.
 *
 * Lines are from your side: positive adds to what they owe you. Their bills and money you lent are on their side;
 * bills they paid for you and money you borrowed are on yours. Money they paid you, and refunds that lower what they
 * owe, pay off their side oldest first; money you paid them, and refunds that lower what you owe, pay off yours.
 * Payments beyond one side's items are money paid ahead: what's left of it is owed back, so it shows as an item on the
 * other side. The open amounts always add up to the balance.
 */
object PendingList {

    fun between(oldestFirst: List<HistoryLine>): Pending {
        fun isPayment(l: HistoryLine) = l.kind == LedgerKind.SETTLEMENT || l.entryType == "REFUND"
        val theirItems = oldestFirst.filter { !isPayment(it) && it.amountPaise > 0 }
        val yourItems = oldestFirst.filter { !isPayment(it) && it.amountPaise < 0 }
        // Payments lowering what they owe are negative; payments lowering what you owe are positive.
        val theirPaid = oldestFirst.filter { isPayment(it) && it.amountPaise < 0 }.sumOf { -it.amountPaise }
        val yourPaid = oldestFirst.filter { isPayment(it) && it.amountPaise > 0 }.sumOf { it.amountPaise }
        val (theirs, theirAhead) = payOff(theirItems.map { PendingItem(it, it.amountPaise) }, theirPaid)
        val (yours, yourAhead) = payOff(yourItems.map { PendingItem(it, -it.amountPaise) }, yourPaid)
        return Pending(
            theyOwe = theirs + listOfNotNull(yourAhead.takeIf { it > 0 }?.let { PendingItem(null, it) }),
            youOwe = yours + listOfNotNull(theirAhead.takeIf { it > 0 }?.let { PendingItem(null, it) }),
        )
    }

    /** Takes [paid] off the oldest items first; fully paid items drop out. Returns what's open and what's left over. */
    private fun payOff(items: List<PendingItem>, paid: Long): Pair<List<PendingItem>, Long> {
        var credit = paid
        val open = items.mapNotNull { i ->
            val off = minOf(credit, i.owedPaise)
            credit -= off
            i.copy(paidPaise = off).takeIf { it.leftPaise > 0 }
        }
        return open to credit
    }

    private val DAY = DateTimeFormatter.ofPattern("d MMM")

    /**
     * "4 Dec · Dinner at Toit (Food › Restaurants) · your share ₹600 (₹200 paid)" on their side; "their share" or
     * "borrowed" on yours; "lent" for a loan to them. The event name follows the description. "Paid ahead" for money
     * paid ahead.
     */
    fun itemText(item: PendingItem, theirSide: Boolean): String {
        val l = item.line ?: return "Paid ahead"
        val what = when {
            l.kind == LedgerKind.LOAN -> (if (theirSide) "lent " else "borrowed ") + Money.formatList(item.owedPaise)
            else -> (if (theirSide) "your share " else "their share ") + Money.formatList(item.owedPaise)
        }
        val paid = if (item.paidPaise > 0) " (${Money.formatList(item.paidPaise)} paid)" else ""
        val described = Reminder.describe(l) + (l.eventName?.let { " · $it" } ?: "")
        return "${LocalDate.parse(l.date).format(DAY)} · $described · $what$paid"
    }

    /** The row's main line: "Dinner at Toit (Food › Restaurants)", "Loan · Bike repair", or "Paid ahead". */
    fun itemTitle(item: PendingItem): String = item.line?.let { Reminder.describe(it) } ?: "Paid ahead"

    /** The row's small line: "your share ₹600 · ₹200 paid · Goa trip", "borrowed ₹2,000". Null for paid ahead. */
    fun itemDetail(item: PendingItem, theirSide: Boolean): String? {
        val l = item.line ?: return null
        val what = if (l.kind == LedgerKind.LOAN) (if (theirSide) "lent " else "borrowed ") else (if (theirSide) "your share " else "their share ")
        return listOfNotNull(
            what + Money.formatList(item.owedPaise),
            item.paidPaise.takeIf { it > 0 }?.let { "${Money.formatList(it)} paid" },
            l.eventName,
        ).joinToString(" · ")
    }

    /** The row's date as day and short month, "4" and "Dec". Null for paid ahead. */
    fun itemDay(item: PendingItem): Pair<String, String>? = item.line?.let { LocalDate.parse(it.date) }?.let {
        it.dayOfMonth.toString() to it.format(DateTimeFormatter.ofPattern("MMM"))
    }

    /**
     * The whole list as text to copy and paste (Darsh, 23 Dec 2026):
     * "Pending between me and Rahul", each side with its items and total, then the overall.
     */
    fun copyText(name: String, p: Pending): String = buildString {
        append("Pending between me and $name\n")
        listOf(true to p.theyOwe, false to p.youOwe).forEach { (theirs, items) ->
            if (items.isEmpty()) return@forEach
            append("\n").append(if (theirs) theyOweHeading(name) else youOweHeading(name)).append(":\n")
            items.forEach { i ->
                val head = itemDay(i)?.let { (d, m) -> "$d $m · " }.orEmpty()
                val detail = itemDetail(i, theirs)?.let { " · $it" }.orEmpty()
                append("• ").append(head).append(itemTitle(i)).append(detail).append(": ").append(Money.formatList(i.leftPaise)).append(" left\n")
            }
            append("Total: ").append(Money.formatList(items.sumOf { it.leftPaise })).append('\n')
        }
        overall(name, p)?.let { append("\n").append(it).append('\n') }
    }.trimEnd()

    fun theyOweHeading(name: String): String = "$name owes you"

    fun youOweHeading(name: String): String = "You owe $name"

    /**
     * "Overall, Rahul owes you ₹950" or "Overall, you owe Rahul ₹300"; "Paid ahead ₹200" when that's all that's open.
     * Null when all settled.
     */
    fun overall(name: String, p: Pending): String? {
        val onlyAhead = (p.theyOwe + p.youOwe).let { all -> all.isNotEmpty() && all.all { it.line == null } }
        val b = p.balancePaise
        return when {
            onlyAhead -> "Paid ahead ${Money.formatList(kotlin.math.abs(b))}"
            b > 0 -> "Overall, $name owes you ${Money.formatList(b)}"
            b < 0 -> "Overall, you owe $name ${Money.formatList(-b)}"
            else -> null
        }
    }
}
