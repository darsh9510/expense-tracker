package com.darsh.expensetracker.feature.reports.domain

import java.time.LocalDate
import java.time.YearMonth

/** An account as net worth sees it. [type] is the stored type: CASH, BANK, CREDIT_CARD, UPI_WALLET or INVESTMENT. */
data class NwAccount(val id: String, val type: String, val openingPaise: Long, val openingDate: LocalDate, val included: Boolean)

/** An entry's effect on accounts: the same rule as account balances (spec 2.1). */
data class NwMove(val accountId: String?, val toAccountId: String?, val type: String, val direction: String?, val amountPaise: Long, val date: LocalDate)

/** A ledger line with a person: positive, they owe you; negative, you owe them. */
data class NwLine(val personId: String, val amountPaise: Long, val date: LocalDate)

/** A fund purchase ([unitsX10000] 0 while waiting for its NAV) or sale, in an investment account (spec 6.7). */
data class NwHolding(val accountId: String, val fundId: String, val isSale: Boolean, val date: LocalDate, val unitsX10000: Long, val amountPaise: Long)

/** One day's NAV of a fund. */
data class NwNav(val fundId: String, val date: LocalDate, val navX10000: Long)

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
        // Loans and balance fixes (spec 13.2) follow their direction.
        m.accountId == accountId && (m.type == "DEBT" || m.type == "ADJUSTMENT") && m.direction == "IN" -> m.amountPaise
        m.accountId == accountId && (m.type == "DEBT" || m.type == "ADJUSTMENT") && m.direction == "OUT" -> -m.amountPaise
        m.toAccountId == accountId && m.type == "TRANSFER" -> m.amountPaise
        else -> 0L
    }

    /**
     * Net worth at the end of [date], or with every entry when [date] is null (the live figure, the same as the
     * Accounts and People screens). Accounts not counted in net worth, and accounts opened later, are left out.
     */
    fun at(
        date: LocalDate?, accounts: List<NwAccount>, moves: List<NwMove>, lines: List<NwLine>,
        holdings: List<NwHolding> = emptyList(), navs: List<NwNav> = emptyList(),
    ): NetWorth = Prepared(accounts, moves, lines, holdings, navs).at(date)

    /**
     * Everything net worth needs, sorted once, so each month is a quick look-up instead of a pass over every entry
     * (spec 9.5: ten years of entries). Each account keeps its running balance by day.
     */
    private class Prepared(
        val accounts: List<NwAccount>, moves: List<NwMove>, val lines: List<NwLine>,
        val holdings: List<NwHolding>, navs: List<NwNav>,
    ) {
        val navsByFund = navs.groupBy { it.fundId }.mapValues { (_, l) -> l.sortedBy { it.date } }
        private val days = HashMap<String, LongArray>()
        private val running = HashMap<String, LongArray>()

        init {
            val ids = accounts.map { it.id }.toSet()
            val byAccount = HashMap<String, MutableList<Pair<Long, Long>>>()
            val opening = accounts.associate { it.id to it.openingDate }
            moves.forEach { m ->
                listOfNotNull(m.accountId, m.toAccountId).distinct().filter { it in ids }.forEach { id ->
                    if (!m.date.isBefore(opening.getValue(id))) {
                        val e = effect(m, id)
                        if (e != 0L) byAccount.getOrPut(id) { mutableListOf() }.add(m.date.toEpochDay() to e)
                    }
                }
            }
            byAccount.forEach { (id, list) ->
                list.sortBy { it.first }
                val d = LongArray(list.size)
                val r = LongArray(list.size)
                var sum = 0L
                list.forEachIndexed { i, (day, e) -> sum += e; d[i] = day; r[i] = sum }
                days[id] = d
                running[id] = r
            }
        }

        /** What entries added to [accountId] up to the end of [date] (all of them for null). */
        fun moved(accountId: String, date: LocalDate?): Long {
            val r = running[accountId] ?: return 0L
            if (date == null) return r.last()
            val d = days.getValue(accountId)
            val target = date.toEpochDay()
            // The last index on or before the day.
            var lo = 0
            var hi = d.size - 1
            var found = -1
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (d[mid] <= target) { found = mid; lo = mid + 1 } else hi = mid - 1
            }
            return if (found < 0) 0L else r[found]
        }

        fun at(date: LocalDate?): NetWorth {
            var cash = 0L
            var invest = 0L
            var dues = 0L
            accounts.filter { it.included && (date == null || !it.openingDate.isAfter(date)) }.forEach { a ->
                val balance = a.openingPaise + moved(a.id, date)
                when {
                    a.type == "INVESTMENT" -> invest += fundsValue(a.id, date, holdings, navsByFund) ?: balance
                    a.type == "CREDIT_CARD" && balance < 0 -> dues += -balance
                    else -> cash += balance // a card in credit is money you have
                }
            }
            val people = lines.filter { date == null || !it.date.isAfter(date) }.groupBy { it.personId }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }
            return NetWorth(cash, invest, dues, people.values.filter { it > 0 }.sum(), -people.values.filter { it < 0 }.sum())
        }
    }

    /**
     * What an investment account's funds are worth at the end of [date] (spec 6.7): units held × the newest NAV on or
     * before that day. A purchase still waiting for its NAV counts at what was paid. Null when the account holds no
     * funds, or a fund it holds has no NAV yet for that day, so the account's balance is used instead.
     */
    fun fundsValue(accountId: String, date: LocalDate?, holdings: List<NwHolding>, navsByFund: Map<String, List<NwNav>>): Long? {
        val mine = holdings.filter { it.accountId == accountId && (date == null || !it.date.isAfter(date)) }
        if (mine.isEmpty()) return null
        var total = 0L
        mine.groupBy { it.fundId }.forEach { (fundId, rows) ->
            val pending = rows.filter { !it.isSale && it.unitsX10000 == 0L }.sumOf { it.amountPaise }
            val units = rows.sumOf { if (it.isSale) -it.unitsX10000 else it.unitsX10000 }
            if (units != 0L) {
                val nav = navsByFund[fundId].orEmpty().lastOrNull { date == null || !it.date.isAfter(date) } ?: return null
                total += java.math.BigInteger.valueOf(units).multiply(java.math.BigInteger.valueOf(nav.navX10000))
                    .add(java.math.BigInteger.valueOf(500_000)).divide(java.math.BigInteger.valueOf(1_000_000)).toLong()
            }
            total += pending
        }
        return total
    }

    /** Net worth at the end of each of the last [months] months, the current one as of today, oldest first. */
    fun history(
        today: LocalDate, accounts: List<NwAccount>, moves: List<NwMove>, lines: List<NwLine>, months: Int = MONTHS,
        holdings: List<NwHolding> = emptyList(), navs: List<NwNav> = emptyList(),
    ): List<Pair<YearMonth, NetWorth>> {
        val now = YearMonth.from(today)
        val prepared = Prepared(accounts, moves, lines, holdings, navs)
        return (months - 1 downTo 0).map { back ->
            val m = now.minusMonths(back.toLong())
            m to prepared.at(if (m == now) null else m.atEndOfMonth())
        }
    }
}
