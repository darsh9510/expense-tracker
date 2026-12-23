package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import java.time.YearMonth

/**
 * The sums behind one category's page (spec 13.3), by the same rules as Home, Where it went and Reports: your share
 * of expenses, less refunds of them (counted in the month of the expense). Income categories add up income.
 */
object CategoryPage {

    /** A category's usual monthly amount: the average of up to 3 full months before, and how many months it used. */
    data class Usual(val paise: Long, val months: Int)

    private fun matches(e: EntryRow, categoryId: String, sub: String?) =
        e.categoryId == categoryId && (sub == null || (e.subcategoryName ?: EntryList.NO_SUBCATEGORY) == sub)

    /** The entries counted for the category (and [sub], a subcategory name, if given), newest first. */
    fun entries(entries: List<EntryRow>, categoryId: String, income: Boolean, sub: String? = null): List<EntryRow> =
        entries.filter { (if (income) it.type == "INCOME" else it.type == "EXPENSE") && matches(it, categoryId, sub) }
            .sortedWith(compareByDescending<EntryRow> { it.date }.thenBy { it.time == null }.thenByDescending { it.time ?: "" })

    /**
     * Each month's total for the category, months following the start day (spec 18.1). [refunds] are refunds of expenses in these months, carrying the expense's
     * category; each is taken off the month of its expense, which is found among [entries].
     */
    fun monthTotals(entries: List<EntryRow>, refunds: List<EntryRow>, categoryId: String, income: Boolean, sub: String? = null): Map<YearMonth, Long> {
        val counted = entries(entries, categoryId, income, sub)
        val totals = counted.groupBy { com.darsh.expensetracker.core.common.PayMonth.of(java.time.LocalDate.parse(it.date)) }.mapValues { (_, v) -> v.sumOf { it.mySharePaise } }.toMutableMap()
        if (!income) {
            val expenseMonth = entries.associate { it.id to com.darsh.expensetracker.core.common.PayMonth.of(java.time.LocalDate.parse(it.date)) }
            refunds.filter { matches(it, categoryId, sub) }.forEach { r ->
                val m = r.refundOfId?.let { expenseMonth[it] } ?: return@forEach
                totals[m] = (totals[m] ?: 0) - r.mySharePaise
            }
        }
        return totals
    }

    /**
     * The usual amount for [month]: the average of the 3 months before it, leaving out months before [firstMonth]
     * (the first month with any entry). Null when there is no full month before.
     */
    fun usual(totals: Map<YearMonth, Long>, month: YearMonth, firstMonth: YearMonth?): Usual? {
        val months = (1..3).map { month.minusMonths(it.toLong()) }.filter { firstMonth != null && it >= firstMonth }
        if (months.isEmpty()) return null
        return Usual(months.sumOf { totals[it] ?: 0 } / months.size, months.size)
    }

    /** "₹2,300 less than last month", "₹800 more than last month" or "Same as last month". */
    fun compareLine(nowPaise: Long, lastPaise: Long): String {
        val d = nowPaise - lastPaise
        return when {
            d == 0L -> "Same as last month"
            d < 0 -> "${Money.formatList(-d)} less than last month"
            else -> "${Money.formatList(d)} more than last month"
        }
    }

    /** "Usual ₹2,600 a month", or "Usual ₹2,600 a month (2 months)" with fewer than 3. */
    fun usualLine(u: Usual): String = "Usual ${Money.formatList(u.paise)} a month" + if (u.months < 3) " (${u.months} month${if (u.months == 1) "" else "s"})" else ""
}
