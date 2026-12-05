package com.darsh.expensetracker.feature.reports.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate

/**
 * One entry as reports see it. [reportDate] is the day it counts on: its own date, except a refund linked to an
 * expense, which counts on the expense's date and in its category (spec 2.6), so it lowers the month the money went.
 */
data class ReportEntry(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val reportDate: String,
    val refundOfId: String?,
    val categoryId: String?,
    val subcategoryId: String?,
    val accountId: String?,
    val toAccountId: String?,
    val note: String?,
    /** Tags on the entry (a linked refund carries its expense's), for filters (spec 5.8). */
    val tagIds: Set<String> = emptySet(),
    /** People the entry involves: split with, paid by, lent to or settled with (spec 5.8). */
    val personIds: Set<String> = emptySet(),
) {
    val day: LocalDate get() = LocalDate.parse(reportDate)
    val isLinkedRefund: Boolean get() = type == TYPE_REFUND && refundOfId != null
    val isCashback: Boolean get() = type == TYPE_REFUND && refundOfId == null

    companion object {
        const val TYPE_EXPENSE = "EXPENSE"
        const val TYPE_INCOME = "INCOME"
        const val TYPE_REFUND = "REFUND"
    }
}

/** Spent and income for a period. */
data class Totals(val spentPaise: Long, val incomePaise: Long)

/** How a figure changed from the period before. [percent] is null when the period before had nothing. */
data class Change(val nowPaise: Long, val beforePaise: Long) {
    val differencePaise: Long get() = nowPaise - beforePaise
    /** Whole percent, rounded half away from zero; null when there is nothing to compare with. */
    val percent: Long? get() = if (beforePaise == 0L) null else {
        val scaled = Math.abs(differencePaise) * 100
        val rounded = (scaled * 2 + beforePaise) / (beforePaise * 2)
        if (differencePaise < 0) -rounded else rounded
    }
}

/** The money rules every report shares (spec 5.1). The same as Home: only your share counts. */
object ReportMath {

    /** Spending: your share of expenses minus refunds linked to them. Transfers and debts never count. */
    fun spent(entries: List<ReportEntry>): Long =
        entries.sumOf { e ->
            when {
                e.type == ReportEntry.TYPE_EXPENSE -> e.mySharePaise
                e.isLinkedRefund -> -e.mySharePaise
                else -> 0L
            }
        }

    /** Income: income entries plus standalone cashback. */
    fun income(entries: List<ReportEntry>): Long =
        entries.filter { it.type == ReportEntry.TYPE_INCOME || it.isCashback }.sumOf { it.mySharePaise }

    fun inPeriod(entries: List<ReportEntry>, period: Period): List<ReportEntry> = entries.filter { it.day in period }

    fun totals(entries: List<ReportEntry>, period: Period): Totals = inPeriod(entries, period).let { Totals(spent(it), income(it)) }

    /**
     * "₹2,100 less than November (10% down)", "₹500 more than last week (25% up)", "the same as 2025",
     * or "nothing in November" when the period before had nothing.
     */
    fun changeText(change: Change, previousName: String): String {
        if (change.beforePaise == 0L) return if (change.nowPaise == 0L) "the same as $previousName" else "nothing in $previousName"
        val diff = change.differencePaise
        if (diff == 0L) return "the same as $previousName"
        val pct = change.percent?.let { Math.abs(it) }
        val word = if (diff < 0) "less" else "more"
        val dir = if (diff < 0) "down" else "up"
        return Money.formatList(Math.abs(diff)) + " $word than $previousName ($pct% $dir)"
    }
}
