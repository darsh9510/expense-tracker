package com.darsh.expensetracker.feature.reports.domain

import com.darsh.expensetracker.core.common.BankCharge
import com.darsh.expensetracker.core.common.Money

/** The Bank charges line on Reports' Spending tab (spec 18.4). */
data class BankChargesLine(val tagId: String, val totalPaise: Long, val count: Int) {
    /** "Bank charges ₹1,240 · 6 entries". */
    val text: String get() = "Bank charges ${Money.formatList(totalPaise)} · $count ${if (count == 1) "entry" else "entries"}"

    companion object {
        /** The tag's id among the report's tag choices, or null when no tag is called "Bank charge". */
        fun tagId(tags: List<Pair<String, String>>): String? = tags.firstOrNull { BankCharge.isTag(it.second) }?.first

        /**
         * From the period's entries: your share of tagged expenses, less refunds linked to them (a linked refund carries
         * its expense's tags). Null when the period has no tagged expense.
         */
        fun of(entries: List<ReportEntry>, tagId: String?): BankChargesLine? {
            tagId ?: return null
            val tagged = entries.filter { tagId in it.tagIds }
            val count = tagged.count { it.type == ReportEntry.TYPE_EXPENSE }
            if (count == 0) return null
            return BankChargesLine(tagId, ReportMath.spent(tagged), count)
        }
    }
}
