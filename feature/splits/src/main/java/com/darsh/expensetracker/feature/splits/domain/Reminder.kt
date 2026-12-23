package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** One entry still open in a reminder: what they owe on it and what's been paid off it. */
data class OpenItem(val line: HistoryLine, val owedPaise: Long, val paidPaise: Long) {
    val leftPaise: Long get() = owedPaise - paidPaise
}

/** The WhatsApp reminder (spec 3.9). */
object Reminder {

    /**
     * What's still open, oldest first. Everything that lowers what they owe (payments back, bills they
     * paid, refunds) is taken off the oldest entries first; entries fully paid off drop out.
     */
    fun open(oldestFirst: List<HistoryLine>): List<OpenItem> {
        var credit = oldestFirst.filter { it.amountPaise < 0 }.sumOf { -it.amountPaise }
        return oldestFirst.filter { it.amountPaise > 0 }.mapNotNull { l ->
            val paid = minOf(credit, l.amountPaise)
            credit -= paid
            OpenItem(l, l.amountPaise, paid).takeIf { it.leftPaise > 0 }
        }
    }

    /** "Food › Restaurants", or just "Food" when the entry has no subcategory. */
    private fun category(l: HistoryLine): String? = l.categoryName?.let { c -> l.subcategoryName?.let { "$c › $it" } ?: c }

    /** "Dinner at Toit (Food › Restaurants)", "Transport › Cab", "Loan · For his bike repair", "Shared bill". */
    internal fun describe(l: HistoryLine): String = when (l.kind) {
        LedgerKind.LOAN -> l.what?.takeIf { it != l.categoryName }?.let { "Loan · $it" } ?: "Loan"
        else -> {
            val cat = category(l)
            val what = l.what?.takeIf { it != l.categoryName }
            val text = when {
                what != null && cat != null -> "$what ($cat)"
                else -> what ?: cat ?: "Shared bill"
            }
            (if (l.entryType == "REFUND") "Refund · " else "") + text
        }
    }

    /**
     * The message, exactly as previewed and copied:
     * "Hi Rahul, here's what's pending between us:" then a line per open entry, the total and a sign-off.
     * [eventName] limits it to one event (spec 3.5).
     */
    fun message(name: String, items: List<OpenItem>, eventName: String? = null): String {
        val day = DateTimeFormatter.ofPattern("d MMM")
        val lines = items.map { o ->
            val what = if (o.line.kind == LedgerKind.LOAN) "lent ${Money.formatList(o.owedPaise)}" else "your share ${Money.formatList(o.owedPaise)}"
            val paid = if (o.paidPaise > 0) " (${Money.formatList(o.paidPaise)} paid)" else ""
            "• ${LocalDate.parse(o.line.date).format(day)} · ${describe(o.line)} · $what$paid"
        }
        val total = items.sumOf { it.leftPaise }
        return buildString {
            append("Hi $name, here's what's pending between us")
            if (eventName != null) append(" for $eventName")
            // Blank lines between the parts, so it reads well in WhatsApp (11 Dec 2026).
            append(":\n\n")
            lines.forEach { append(it).append('\n') }
            append("\nTotal you owe: ${Money.formatList(total)}\n\n")
            append("Sent from my expense tracker.")
        }
    }

    /** WhatsApp wants the number as digits with the country code and no "+". */
    fun whatsappNumber(phone: String?): String? = phone?.filter(Char::isDigit)?.takeIf { it.length >= 8 }
}
