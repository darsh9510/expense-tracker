package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money

/** One line of a person's history as stored, oldest first. */
data class HistoryLine(
    val id: String,
    val amountPaise: Long,
    val kind: LedgerKind,
    val date: String,
    val transactionId: String?,
    /** What it was: the bill's note, else its category. */
    val what: String?,
    val eventName: String?,
    /** The entry's type, such as EXPENSE, REFUND or DEBT. */
    val entryType: String?,
    val categoryName: String? = null,
    val eventId: String? = null,
    val subcategoryName: String? = null,
)

/** A history line ready to show: with the balance after it. */
data class HistoryItem(val line: HistoryLine, val title: String, val runningPaise: Long)

/** A person's screen (spec 3.7). */
object PersonHistory {

    /** Adds the running balance after each line and puts the newest first. */
    fun items(oldestFirst: List<HistoryLine>): List<HistoryItem> {
        var running = 0L
        return oldestFirst.map { l ->
            running += l.amountPaise
            HistoryItem(l, titleOf(l), running)
        }.reversed()
    }

    /** "Dinner at Toit", "Refund · Dinner at Toit", "Loan" or "Settle up". */
    fun titleOf(l: HistoryLine): String = when (l.kind) {
        LedgerKind.LOAN -> l.what?.let { "Loan · $it" } ?: "Loan"
        LedgerKind.SETTLEMENT -> "Settle up"
        LedgerKind.SPLIT -> {
            // A bill with no note is named by its category, and its subcategory when it has one: "Transport › Cab".
            val what = if (l.what != null && l.what == l.categoryName && l.subcategoryName != null) "${l.what} › ${l.subcategoryName}" else l.what ?: "Shared bill"
            if (l.entryType == "REFUND") "Refund · $what" else what
        }
    }

    /** The top of the screen: "Rahul owes you ₹1,250", "You owe Rahul ₹300" or "All settled". */
    fun headline(name: String, balancePaise: Long): String = when {
        balancePaise > 0 -> "$name owes you ${Money.formatList(balancePaise)}"
        balancePaise < 0 -> "You owe $name ${Money.formatList(-balancePaise)}"
        else -> "All settled"
    }

    /** A line's amount from your side: "+₹400" when it adds to what they owe you, "−₹300" when it takes away. */
    fun amountText(paise: Long): String = (if (paise >= 0) "+" else "−") + Money.formatList(kotlin.math.abs(paise))
}
