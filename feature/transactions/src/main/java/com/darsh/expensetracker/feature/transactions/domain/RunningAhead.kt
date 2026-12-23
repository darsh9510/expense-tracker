package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.PayMonth
import java.time.LocalDate
import java.time.YearMonth

/**
 * A category running well ahead of its usual pace this month (spec 13.5). Pure, so it is tested without a phone.
 * The usual is the average of the last 3 full months, spread evenly over the month.
 */
object RunningAhead {
    const val FROM_DAY = 5
    const val RATIO = 1.5
    const val MIN_OVER_PAISE = 500_00L
    const val MIN_MONTHS = 2

    data class Ahead(val categoryId: String, val name: String, val spentPaise: Long, val usualByNowPaise: Long) {
        val overPaise: Long get() = spentPaise - usualByNowPaise
        val text: String get() =
            "$name is running ahead: ${Money.formatList(spentPaise)} so far, you usually spend about ${Money.formatList(usualByNowPaise)} by now."
    }

    /**
     * The category furthest ahead on [today], or null. [entries] and [refunds] cover the 3 months before this one and
     * this month up to today; [firstMonth] is the month of your first ever entry. [closed] is a category closed today.
     */
    fun find(entries: List<EntryRow>, refunds: List<EntryRow>, today: LocalDate, firstMonth: YearMonth?, closed: String? = null): Ahead? {
        if (PayMonth.dayNumber(today) < FROM_DAY || firstMonth == null) return null
        val now = PayMonth.of(today)
        val before = (1..3).map { now.minusMonths(it.toLong()) }.filter { it >= firstMonth }
        if (before.size < MIN_MONTHS) return null
        val upToToday = entries.filter { it.date <= today.toString() }
        return upToToday.filter { it.type == "EXPENSE" && it.categoryId != null }.map { it.categoryId!! }.distinct()
            .filter { it != closed }
            .mapNotNull { id ->
                val totals = CategoryPage.monthTotals(upToToday, refunds, id, income = false)
                val spent = totals[now] ?: 0
                // Once-a-month payments like rent look "ahead" early in the month: skip them.
                val counts = before.map { m -> upToToday.count { it.type == "EXPENSE" && it.categoryId == id && PayMonth.of(LocalDate.parse(it.date)) == m } }
                if (counts.all { it <= 1 }) return@mapNotNull null
                val usual = before.sumOf { totals[it] ?: 0 } / before.size
                // Whole rupees: "about ₹967" reads better than ₹967.74.
                val byNow = usual * PayMonth.dayNumber(today) / PayMonth.length(now) / 100 * 100
                if (spent < byNow * RATIO || spent - byNow < MIN_OVER_PAISE) return@mapNotNull null
                Ahead(id, upToToday.first { it.categoryId == id }.categoryName ?: "A category", spent, byNow)
            }
            .maxByOrNull { it.overPaise }
    }
}
