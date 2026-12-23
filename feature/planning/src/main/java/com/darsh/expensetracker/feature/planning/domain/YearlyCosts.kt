package com.darsh.expensetracker.feature.planning.domain

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.PayMonth
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A cost that comes once a year: a Yearly subscription (spec 18.2). */
data class YearlyCost(val id: String, val name: String, val amountPaise: Long, val nextDate: LocalDate)

/** Yearly costs, spread over the year (spec 18.2). Pure, so it is tested without a phone. */
object YearlyCosts {
    private val MONTH = DateTimeFormatter.ofPattern("MMMM")

    /** A twelfth of [amountPaise], rounded up to the rupee, so 12 shares never come to less than the cost. */
    fun monthlyShare(amountPaise: Long): Long = (amountPaise + 12 * 100 - 1) / (12 * 100) * 100

    /** Whether [cost] is due in the month holding [today]: then the bill itself counts, not its share. */
    fun dueThisMonth(cost: YearlyCost, today: LocalDate): Boolean = PayMonth.of(cost.nextDate) == PayMonth.of(today)

    /** What to put aside this month: every cost's share, except those due this month. */
    fun putAsideThisMonth(costs: List<YearlyCost>, today: LocalDate): Long =
        costs.filterNot { dueThisMonth(it, today) }.sumOf { monthlyShare(it.amountPaise) }

    /** "Put aside ₹4,500 this month". */
    fun headline(costs: List<YearlyCost>, today: LocalDate): String = "Put aside ${Money.formatList(putAsideThisMonth(costs, today))} this month"

    /** "3 yearly costs, next: Car insurance in March", or the empty line. */
    fun line(costs: List<YearlyCost>, today: LocalDate): String {
        if (costs.isEmpty()) return "Insurance, renewals, festivals: spread them over the year"
        val next = costs.filter { !it.nextDate.isBefore(today) }.minByOrNull { it.nextDate } ?: costs.minBy { it.nextDate }
        val count = if (costs.size == 1) "1 yearly cost" else "${costs.size} yearly costs"
        return "$count, next: ${next.name} in ${next.nextDate.format(MONTH)}"
    }

    /** The sheet's line for one cost: "₹24,000 on 10 Mar · ₹2,000 a month" or "due this month". */
    fun rowText(cost: YearlyCost, today: LocalDate): String {
        val date = cost.nextDate.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
        val share = if (dueThisMonth(cost, today)) "due this month" else Money.formatList(monthlyShare(cost.amountPaise)) + " a month"
        return "${Money.formatList(cost.amountPaise)} on $date · $share"
    }
}
