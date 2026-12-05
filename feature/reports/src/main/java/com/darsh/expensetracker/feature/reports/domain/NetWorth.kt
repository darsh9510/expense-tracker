package com.darsh.expensetracker.feature.reports.domain

import java.time.LocalDate
import java.time.YearMonth

/** An account as net worth sees it. [type] is the stored type: CASH, BANK, CREDIT_CARD, UPI_WALLET or INVESTMENT. */
data class NwAccount(val id: String, val type: String, val openingPaise: Long, val openingDate: LocalDate, val included: Boolean)

/** An entry's effect on accounts: the same rule as account balances (spec 2.1). */
data class NwMove(val accountId: String?, val toAccountId: String?, val type: String, val direction: String?, val amountPaise: Long, val date: LocalDate)

/** A ledger line with a person: positive, they owe you; negative, you owe them. */
data class NwLine(val personId: String, val amountPaise: Long, val date: LocalDate)

/** The parts of net worth (spec 5.7). Card dues and what you owe are positive amounts that are taken away. */
data class NetWorth(
    val cashAndBankPaise: Long,
    val investmentsPaise: Long,
    val cardDuesPaise: Long,
    val owedToYouPaise: Long,
    val youOwePaise: Long,
) {
    val totalPaise: Long get() = cashAndBankPaise + investmentsPaise + owedToYouPaise - cardDuesPaise - youOwePaise
}

object NetWorthMath {
    const val MONTHS = 12

    /** How [m] changes [accountId]'s balance. */
    private fun effect(m: NwMove, accountId: String): Long = when {
        m.accountId == accountId && (m.type == "INCOME" || m.type == "REFUND") -> m.amountPaise
        m.accountId == accountId && (m.type == "EXPENSE" || m.type == "TRANSFER") -> -m.amountPaise
        m.accountId == accountId && m.type == "DEBT" && m.direction == "IN" -> m.amountPaise
        m.accountId == accountId && m.type == "DEBT" && m.direction == "OUT" -> -m.amountPaise
        m.toAccountId == accountId && m.type == "TRANSFER" -> m.amountPaise
        else -> 0L
    }

    /**
     * Net worth at the end of [date], or with every entry when [date] is null (the live figure, the same as the
     * Accounts and People screens). Accounts not counted in net worth, and accounts opened later, are left out.
     */
    fun at(date: LocalDate?, accounts: List<NwAccount>, moves: List<NwMove>, lines: List<NwLine>): NetWorth {
        var cash = 0L
        var invest = 0L
        var dues = 0L
        accounts.filter { it.included && (date == null || !it.openingDate.isAfter(date)) }.forEach { a ->
            val balance = a.openingPaise + moves
                .filter { (it.accountId == a.id || it.toAccountId == a.id) && !it.date.isBefore(a.openingDate) && (date == null || !it.date.isAfter(date)) }
                .sumOf { effect(it, a.id) }
            when {
                a.type == "INVESTMENT" -> invest += balance
                a.type == "CREDIT_CARD" && balance < 0 -> dues += -balance
                else -> cash += balance // a card in credit is money you have
            }
        }
        val people = lines.filter { date == null || !it.date.isAfter(date) }.groupBy { it.personId }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }
        return NetWorth(cash, invest, dues, people.values.filter { it > 0 }.sum(), -people.values.filter { it < 0 }.sum())
    }

    /** Net worth at the end of each of the last [months] months, the current one as of today, oldest first. */
    fun history(today: LocalDate, accounts: List<NwAccount>, moves: List<NwMove>, lines: List<NwLine>, months: Int = MONTHS): List<Pair<YearMonth, NetWorth>> {
        val now = YearMonth.from(today)
        return (months - 1 downTo 0).map { back ->
            val m = now.minusMonths(back.toLong())
            m to at(if (m == now) null else m.atEndOfMonth(), accounts, moves, lines)
        }
    }
}
