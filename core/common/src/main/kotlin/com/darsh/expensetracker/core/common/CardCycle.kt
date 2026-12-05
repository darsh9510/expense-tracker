package com.darsh.expensetracker.core.common

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** One thing that changed what a card owes (spec 4.2). [paise] is always positive. */
data class CardMove(val date: LocalDate, val paise: Long, val kind: Kind) {
    enum class Kind {
        /** Spending: an expense, cash taken out, money lent from the card. Adds to what you owe. */
        CHARGE,
        /** A refund or cashback onto the card. Lowers the period it falls in. */
        CREDIT,
        /** A transfer into the card. Pays the billed amount first. */
        PAYMENT,
    }
}

/**
 * Where a card stands today. [lastStatement] is null before its first statement.
 * [billedLeft] is what is still due from the last statement; [creditPaise] is money paid beyond everything owed.
 */
data class CardStatus(
    val lastStatement: LocalDate?,
    val dueDate: LocalDate?,
    val billedPaise: Long,
    val billedLeft: Long,
    val unbilledPaise: Long,
    val creditPaise: Long,
    val availablePaise: Long?,
) {
    val isPaid: Boolean get() = billedLeft == 0L
    val owedPaise: Long get() = billedLeft + unbilledPaise
}

/** The credit card cycle rules of spec 4.2. Nothing is stored: everything is worked out from the entries. */
object CardCycle {
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")

    /** The statement date in [month]. Day 29, 30 or 31 becomes the last day of a shorter month. */
    fun statementDate(month: YearMonth, day: Int): LocalDate = month.atDay(minOf(day, month.lengthOfMonth()))

    /** The latest statement date on or before [today]. A statement includes its own day. */
    fun lastStatement(today: LocalDate, statementDay: Int): LocalDate {
        val thisMonth = statementDate(YearMonth.from(today), statementDay)
        return if (thisMonth <= today) thisMonth else statementDate(YearMonth.from(today).minusMonths(1), statementDay)
    }

    /** The first due day after the statement date (statement 28 Nov, due day 18: due 18 Dec). */
    fun dueAfter(statement: LocalDate, dueDay: Int): LocalDate {
        val sameMonth = statementDate(YearMonth.from(statement), dueDay)
        return if (sameMonth > statement) sameMonth else statementDate(YearMonth.from(statement).plusMonths(1), dueDay)
    }

    fun status(
        moves: List<CardMove>,
        statementDay: Int,
        dueDay: Int,
        limitPaise: Long?,
        today: LocalDate,
        openingDate: LocalDate,
    ): CardStatus {
        val statement = lastStatement(today, statementDay).takeIf { it >= openingDate }
        fun net(m: CardMove) = when (m.kind) {
            CardMove.Kind.CHARGE -> m.paise
            CardMove.Kind.CREDIT, CardMove.Kind.PAYMENT -> -m.paise
        }
        // What the last statement said you owed: everything up to and including its day.
        val statementOwed = if (statement == null) 0L else moves.filter { it.date <= statement }.sumOf(::net)
        val after = moves.filter { statement == null || it.date > statement }
        val paidSince = after.filter { it.kind == CardMove.Kind.PAYMENT }.sumOf { it.paise }
        val spentSince = after.filter { it.kind != CardMove.Kind.PAYMENT }.sumOf(::net)

        val billed = maxOf(0L, statementOwed)
        val billedLeft = maxOf(0L, billed - paidSince)
        // Payments beyond the bill, and any credit the statement already had, come off the unbilled amount.
        val extra = maxOf(0L, paidSince - billed) + maxOf(0L, -statementOwed)
        val unbilledNet = spentSince - extra
        val unbilled = maxOf(0L, unbilledNet)
        val credit = maxOf(0L, -unbilledNet)
        return CardStatus(
            lastStatement = statement,
            dueDate = statement?.let { dueAfter(it, dueDay) },
            billedPaise = billed,
            billedLeft = billedLeft,
            unbilledPaise = unbilled,
            creditPaise = credit,
            availablePaise = limitPaise?.let { it - billedLeft - unbilled + credit },
        )
    }

    /** "Billed ₹12,400, due 18 Dec", or "Billed: paid". */
    fun billedText(s: CardStatus): String = when {
        s.lastStatement == null -> "No statement yet"
        s.isPaid -> "Billed: paid"
        else -> "Billed " + Money.formatList(s.billedLeft) + ", due " + s.dueDate!!.format(dayMonth)
    }

    /** "Unbilled ₹3,250 since 28 Nov", or the credit in your favour. */
    fun unbilledText(s: CardStatus): String = when {
        s.creditPaise > 0 -> Money.formatList(s.creditPaise) + " in your favour"
        s.lastStatement == null -> "Spent " + Money.formatList(s.unbilledPaise) + " so far"
        else -> "Unbilled " + Money.formatList(s.unbilledPaise) + " since " + s.lastStatement.format(dayMonth)
    }

    /** Checks the days typed on the account form. Both blank means no cycle. Returns an error, or null. */
    fun daysError(statementText: String, dueText: String): String? {
        if (statementText.isBlank() && dueText.isBlank()) return null
        val s = statementText.trim().toIntOrNull()
        val d = dueText.trim().toIntOrNull()
        if (s == null || d == null) return "Enter both the statement day and the due day, or leave both empty."
        if (s !in 1..31 || d !in 1..31) return "Days are from 1 to 31."
        return null
    }
}
