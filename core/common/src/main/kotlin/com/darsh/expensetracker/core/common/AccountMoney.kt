package com.darsh.expensetracker.core.common

import java.time.YearMonth

/** How entries move one account's balance, for the account page (spec 13.1). Same rules as the balance in AccountDao. */
object AccountMoney {

    /**
     * What an entry does to an account's balance, in paise: positive in, negative out, 0 for nothing.
     * [isToAccount] is true when the account is the "to" side of a transfer.
     */
    fun change(type: String, direction: String?, amountPaise: Long, isToAccount: Boolean): Long = when {
        isToAccount -> if (type == "TRANSFER") amountPaise else 0
        type == "INCOME" || type == "REFUND" -> amountPaise
        type == "EXPENSE" || type == "TRANSFER" -> -amountPaise
        (type == "DEBT" || type == "ADJUSTMENT") && direction == "IN" -> amountPaise
        (type == "DEBT" || type == "ADJUSTMENT") && direction == "OUT" -> -amountPaise
        else -> 0
    }

    /** Money in and money out over some entries, both positive. */
    data class InOut(val inPaise: Long, val outPaise: Long) {
        val netPaise: Long get() = inPaise - outPaise
    }

    fun inOut(changes: List<Long>): InOut = InOut(changes.filter { it > 0 }.sum(), -changes.filter { it < 0 }.sum())

    /** The [count] months ending with [now], oldest first. */
    fun lastMonths(now: YearMonth, count: Int = 12): List<YearMonth> = (count - 1 downTo 0).map { now.minusMonths(it.toLong()) }

    /**
     * The balance at the end of each of [months] (oldest first), worked back from today's [currentPaise] and each
     * month's net change. The last month, this month, shows today's balance.
     */
    fun closingBalances(currentPaise: Long, changesByMonth: Map<YearMonth, Long>, months: List<YearMonth>): List<Long> {
        if (months.isEmpty()) return emptyList()
        val last = months.last()
        return months.map { m ->
            if (m == last) currentPaise else currentPaise - changesByMonth.filterKeys { it > m && it <= last }.values.sum()
        }
    }
}
