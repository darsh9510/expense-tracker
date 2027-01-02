package com.darsh.expensetracker.feature.transactions.domain

import java.time.LocalDate
import java.time.YearMonth

/** An entry as the list shows it (spec 2.13). */
data class EntryRow(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val time: String?,
    val note: String?,
    /** For a refund: the expense it belongs to. Null for standalone cashback. */
    val refundOfId: String? = null,
    val categoryId: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val accountName: String?,
    val toAccountName: String?,
    /** Set when a recurring rule made the entry: the list shows a repeat icon (spec 2.7). */
    val recurringRuleId: String? = null,
    /** Loans and settle ups (v0.3): IN or OUT, who with, and LOAN or SETTLEMENT. */
    val direction: String? = null,
    val personName: String? = null,
    /** A bill someone else paid (spec 3.4). */
    val paidByName: String? = null,
    val debtKind: String? = null,
) {
    val isIncome: Boolean get() = type == "INCOME" || type == "REFUND"
    val isRefund: Boolean get() = type == "REFUND"
    val isTransfer: Boolean get() = type == "TRANSFER"
    /** A loan or settle up: money between you and a person, never spending or income. */
    val isDebt: Boolean get() = type == "DEBT"
    /** A balance fix (spec 13.2): moves an account, never spending or income. */
    val isFix: Boolean get() = type == "ADJUSTMENT"

    /** A loan or settle up's title: "Rahul paid you", "You paid Priya", "Lent to Amit", "Borrowed from Amit". */
    val debtTitle: String get() {
        val who = personName ?: "someone"
        return when {
            debtKind == "LOAN" && direction == "OUT" -> "Lent to $who"
            debtKind == "LOAN" -> "Borrowed from $who"
            direction == "IN" -> "$who paid you"
            else -> "You paid $who"
        }
    }
    /** A shared bill where your part is less than the whole (spec 3.3). */
    val isSplit: Boolean get() = type == "EXPENSE" && mySharePaise != amountPaise
}

/** One day of the list, with what was spent that day. */
data class DayGroup(val date: String, val spentPaise: Long, val entries: List<EntryRow>)

/** One line inside a category on the Where it went page: a subcategory, or "Refunds" (negative). */
data class CategoryPart(val name: String, val paise: Long)

data class CategoryTotal(val categoryId: String, val name: String, val icon: String?, val color: String?, val paise: Long)

/** The month's totals on Home and at the top of Transactions. */
data class MonthSummary(val spentPaise: Long, val incomePaise: Long, val topCategories: List<CategoryTotal>)

/** The list rules: grouping and totals. Transfers never count as spending or income. */
/** The third total on the Entries tab (10.4 item 1): a label and an amount in paise. */
data class ThirdTotal(val label: String, val paise: Long)

/** What the list on Entries can be narrowed to: a tapped total (spec 10.4 item 5), or transfers (spec 21.3). */
enum class TotalFilter(val label: String) {
    SPENT("spent"), INCOME("income"), TRANSFERS("transfers");

    companion object {
        /** What tapping [tapped] does when [current] is on: the same one again turns the filter off. */
        fun tap(current: TotalFilter?, tapped: TotalFilter): TotalFilter? = if (current == tapped) null else tapped
    }
}

object EntryList {

    /**
     * The entries behind a total (spec 10.4 item 5), in the same order. Spent: expenses and the refunds that lower
     * them. Income: income and standalone cashback, the same rule as [summary]. Transfers: money moved between your
     * own accounts (spec 21.3). Null shows everything.
     */
    fun filtered(entries: List<EntryRow>, filter: TotalFilter?): List<EntryRow> = when (filter) {
        null -> entries
        TotalFilter.SPENT -> entries.filter { it.type == "EXPENSE" || (it.isRefund && it.refundOfId != null) }
        TotalFilter.INCOME -> entries.filter { it.type == "INCOME" || (it.isRefund && it.refundOfId == null) }
        TotalFilter.TRANSFERS -> entries.filter { it.isTransfer }
    }

    /**
     * The third total on the Entries tab (spec 10.4 item 1). This month: safe to spend, the same figure as Home
     * ("Over by" when it's below zero), or nothing while it's still loading. A past month: what was left over,
     * income minus spent. A later month: nothing, because its entries are only planned (spec 21.1).
     */
    fun thirdTotal(month: YearMonth, thisMonth: YearMonth, summary: MonthSummary, safeToSpendPaise: Long?): ThirdTotal? =
        if (month == thisMonth) {
            safeToSpendPaise?.let { if (it < 0) ThirdTotal("Over by", -it) else ThirdTotal("Available", it) }
        } else if (month > thisMonth) {
            null
        } else {
            ThirdTotal("Left over", summary.incomePaise - summary.spentPaise)
        }


    /** What an entry adds to "spent": your own share of expenses. Transfers, income and refunds add nothing. */
    fun spentBy(e: EntryRow): Long = if (e.type == "EXPENSE") e.mySharePaise else 0

    /** Groups entries (already newest first) by day, keeping their order. */
    fun byDay(entries: List<EntryRow>): List<DayGroup> =
        entries.groupBy { it.date }.map { (date, rows) -> DayGroup(date, rows.sumOf(::spentBy), rows) }

    /**
     * A month's totals. [refundsOfMonth] are refunds of this month's expenses, whenever they arrived,
     * carrying the original expense's category: they lower this month's spending (spec 2.6).
     * Standalone cashback (a refund linked to nothing) counts as income.
     */
    fun summary(entries: List<EntryRow>, refundsOfMonth: List<EntryRow> = emptyList(), top: Int = 3): MonthSummary {
        val spent = entries.sumOf(::spentBy) - refundsOfMonth.sumOf { it.mySharePaise }
        val income = entries.filter { it.type == "INCOME" || (it.isRefund && it.refundOfId == null) }.sumOf { it.mySharePaise }
        val refundedByCategory = refundsOfMonth.filter { it.categoryId != null }.groupBy { it.categoryId!! }
            .mapValues { (_, rows) -> rows.sumOf { it.mySharePaise } }
        val tops = entries.filter { it.type == "EXPENSE" && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .map { (id, rows) ->
                val first = rows.first()
                val net = rows.sumOf { it.mySharePaise } - (refundedByCategory[id] ?: 0)
                CategoryTotal(id, first.categoryName ?: "Unknown", first.categoryIcon, first.categoryColor, net)
            }
            .filter { it.paise > 0 }
            .sortedByDescending { it.paise }
            .take(top)
        return MonthSummary(spent, income, tops)
    }

    /** Whole percent of [total], rounded half up (the Where it went page, spec 10.4 item 4). */
    fun percentOf(part: Long, total: Long): Int = if (total <= 0) 0 else ((part * 200 + total) / (total * 2)).toInt()

    /**
     * One category's spending this month split by subcategory, biggest first, for the Where it went page
     * (spec 10.4 item 4). Refunds don't say which subcategory they belong to, so they come last as one
     * negative "Refunds" line, and the lines always add up to the category's total.
     */
    fun categoryParts(entries: List<EntryRow>, refundsOfMonth: List<EntryRow>, categoryId: String): List<CategoryPart> {
        val parts = entries.filter { it.type == "EXPENSE" && it.categoryId == categoryId }
            .groupBy { it.subcategoryName }
            .map { (name, rows) -> CategoryPart(name ?: NO_SUBCATEGORY, rows.sumOf { it.mySharePaise }) }
            .sortedByDescending { it.paise }
        val refunded = refundsOfMonth.filter { it.categoryId == categoryId }.sumOf { it.mySharePaise }
        return if (refunded == 0L) parts else parts + CategoryPart(REFUNDS, -refunded)
    }

    /** A category's expenses this month, newest first, for the Where it went page. */
    fun entriesOf(entries: List<EntryRow>, categoryId: String): List<EntryRow> =
        entries.filter { it.type == "EXPENSE" && it.categoryId == categoryId }.sortedWith(compareByDescending<EntryRow> { it.date }.thenByDescending { it.time })

    const val NO_SUBCATEGORY = "No subcategory"
    const val REFUNDS = "Refunds"

    /** The first and last day of a month, as "yyyy-MM-dd", for the database query. */
    fun monthRange(month: YearMonth): Pair<String, String> = com.darsh.expensetracker.core.common.PayMonth.range(month)

    /** "Today", "Yesterday" or "Fri, 4 Dec". */
    fun dayLabel(date: String, today: LocalDate): String {
        val d = LocalDate.parse(date)
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> d.format(java.time.format.DateTimeFormatter.ofPattern(if (d.year == today.year) "EEE, d MMM" else "EEE, d MMM yyyy"))
        }
    }
}
