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
    val categoryId: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val accountName: String?,
    val toAccountName: String?,
) {
    val isIncome: Boolean get() = type == "INCOME" || type == "REFUND"
    val isTransfer: Boolean get() = type == "TRANSFER"
}

/** One day of the list, with what was spent that day. */
data class DayGroup(val date: String, val spentPaise: Long, val entries: List<EntryRow>)

data class CategoryTotal(val categoryId: String, val name: String, val icon: String?, val color: String?, val paise: Long)

/** The month's totals on Home and at the top of Transactions. */
data class MonthSummary(val spentPaise: Long, val incomePaise: Long, val topCategories: List<CategoryTotal>)

/** The list rules: grouping and totals. Transfers never count as spending or income. */
object EntryList {

    /** What an entry adds to "spent": your own share of expenses. Transfers, income and refunds add nothing. */
    fun spentBy(e: EntryRow): Long = if (e.type == "EXPENSE") e.mySharePaise else 0

    /** Groups entries (already newest first) by day, keeping their order. */
    fun byDay(entries: List<EntryRow>): List<DayGroup> =
        entries.groupBy { it.date }.map { (date, rows) -> DayGroup(date, rows.sumOf(::spentBy), rows) }

    fun summary(entries: List<EntryRow>, top: Int = 3): MonthSummary {
        val spent = entries.sumOf(::spentBy)
        val income = entries.filter { it.type == "INCOME" }.sumOf { it.mySharePaise }
        val tops = entries.filter { it.type == "EXPENSE" && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .map { (id, rows) ->
                val first = rows.first()
                CategoryTotal(id, first.categoryName ?: "Unknown", first.categoryIcon, first.categoryColor, rows.sumOf { it.mySharePaise })
            }
            .sortedByDescending { it.paise }
            .take(top)
        return MonthSummary(spent, income, tops)
    }

    /** The first and last day of a month, as "yyyy-MM-dd", for the database query. */
    fun monthRange(month: YearMonth): Pair<String, String> = month.atDay(1).toString() to month.atEndOfMonth().toString()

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
