package com.darsh.expensetracker.feature.planning.domain

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingKind
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/** An account for safe to spend: its type, live balance and whether it counts in net worth. */
data class SpendAccount(val id: String, val type: String, val balancePaise: Long, val included: Boolean, val name: String = "")

/** One cash, bank or UPI account's own safe to spend: its balance less the bills still to come from it this month. */
data class AccountSafe(val id: String, val name: String, val balancePaise: Long, val billsPaise: Long) {
    val totalPaise: Long get() = balancePaise - billsPaise
}

/** The parts of safe to spend (spec 6.3), each shown in its breakdown so the sum can be checked by hand. */
data class SafeToSpend(
    val moneyPaise: Long,
    val cardOwedPaise: Long,
    val bills: List<Upcoming>,
    val goalsPaise: Long,
    val daysLeft: Int,
    /** Each cash, bank and UPI account on its own (Darsh, 13 Dec 2026, D-70). */
    val accounts: List<AccountSafe> = emptyList(),
    /** Put aside this month for yearly costs (spec 18.2). */
    val yearlyPaise: Long = 0,
) {
    val billsPaise: Long get() = bills.sumOf { it.amountPaise }
    val totalPaise: Long get() = moneyPaise - cardOwedPaise - billsPaise - goalsPaise - yearlyPaise

    /**
     * What no one account carries: owed on cards, goal plans, and bills with no account or paid by card. With the
     * accounts' own figures it adds up to [totalPaise].
     */
    val sharedPaise: Long get() = totalPaise - accounts.sumOf { it.totalPaise }

    /** Per day for the days left, counting today, rounded down to the rupee. Null when over. */
    val perDayPaise: Long? get() = if (totalPaise < 0) null else totalPaise / daysLeft / 100 * 100
}

/** The rules of specs 6.3 and 6.4. Pure, so they are tested without a phone. */
object Planner {
    const val DAYS_AHEAD = 30L
    private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)

    /** The window of spec 6.4: today and the next 30 days. */
    fun window(today: LocalDate): Pair<LocalDate, LocalDate> = today to today.plusDays(DAYS_AHEAD)

    fun sorted(items: List<Upcoming>): List<Upcoming> = items.sortedWith(compareBy({ it.date }, { it.flow != MoneyFlow.OUT }, { it.name }))

    /** "Today", "Tomorrow" or "Mon 14 Dec". */
    fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.plusDays(1) -> "Tomorrow"
        else -> date.format(DAY)
    }

    /** Money going out in the list. Income and moves between your accounts aren't added. */
    fun totalOut(items: List<Upcoming>): Long = items.filter { it.flow == MoneyFlow.OUT }.sumOf { it.amountPaise }

    /**
     * Safe to spend (spec 6.3) = cash, bank and UPI money that counts in net worth − everything owed on cards
     * − bills still to come this month (subscriptions, SIPs, recurring expenses; card payments are already in what's
     * owed) − goal plans not yet set aside this month − this month's share of yearly costs (spec 18.2).
     */
    fun safeToSpend(today: LocalDate, accounts: List<SpendAccount>, upcoming: List<Upcoming>, goalPlansLeftPaise: Long, yearlyPaise: Long = 0): SafeToSpend {
        val live = accounts.filter { it.included }
        val money = live.filter { it.type == "CASH" || it.type == "BANK" || it.type == "UPI_WALLET" }.sumOf { it.balancePaise }
        val owed = live.filter { it.type == "CREDIT_CARD" && it.balancePaise < 0 }.sumOf { -it.balancePaise }
        // The month may start on payday (spec 18.1).
        val monthEnd = com.darsh.expensetracker.core.common.PayMonth.end(com.darsh.expensetracker.core.common.PayMonth.of(today))
        val bills = upcoming.filter { it.flow == MoneyFlow.OUT && it.kind != UpcomingKind.CARD && it.date in today..monthEnd }
        val daysLeft = com.darsh.expensetracker.core.common.PayMonth.daysLeft(today)
        val each = live.filter { it.type == "CASH" || it.type == "BANK" || it.type == "UPI_WALLET" }.map { a ->
            AccountSafe(a.id, a.name, a.balancePaise, bills.filter { it.accountId == a.id }.sumOf { it.amountPaise })
        }.sortedByDescending { it.totalPaise }
        return SafeToSpend(money, owed, sorted(bills), goalPlansLeftPaise, daysLeft, each, yearlyPaise)
    }

    /** "₹25,351 safe to spend" and "₹938 a day for 27 days", or "₹3,200 over". */
    fun headline(s: SafeToSpend): String =
        if (s.totalPaise < 0) Money.formatList(-s.totalPaise) + " over" else Money.formatList(s.totalPaise) + " safe to spend"

    fun perDayText(s: SafeToSpend): String? = s.perDayPaise?.let {
        Money.formatList(it) + " a day for " + s.daysLeft + if (s.daysLeft == 1) " day" else " days"
    }
}
