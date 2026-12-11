package com.darsh.expensetracker.feature.planning.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.YearMonth

/** One saved budget row: a category's monthly limit from [effectiveFrom] (a month like "2026-12"). Null category = all spending. */
data class BudgetLimit(
    val id: String,
    val categoryId: String?,
    val amountPaise: Long,
    val effectiveFrom: String,
    /** The percents this budget warns at (spec 10.6). Empty means no alerts. */
    val alertPoints: List<Int> = Budgets.DEFAULT_POINTS,
)

/** An entry as budgets see it. [categoryId] is the top-level category (a linked refund carries its expense's). */
data class SpendEntry(val type: String, val mySharePaise: Long, val refundOfId: String?, val categoryId: String?)

/** How a budget stands this month. */
enum class BudgetLevel { OK, WARNING, OVER }

data class BudgetStatus(
    /** The budget row that applies this month. */
    val budgetId: String,
    val categoryId: String?,
    val limitPaise: Long,
    val spentPaise: Long,
    /** The percents this budget warns at (spec 10.6). Empty means no alerts. */
    val alertPoints: List<Int> = Budgets.DEFAULT_POINTS,
) {
    val leftPaise: Long get() = limitPaise - spentPaise

    /** Whole percent used, rounded down, so 79.9% still shows as 79%. */
    val percent: Int get() = if (limitPaise <= 0) 0 else ((spentPaise.coerceAtLeast(0) * 100) / limitPaise).toInt()

    val level: BudgetLevel get() = when {
        spentPaise >= limitPaise -> BudgetLevel.OVER
        spentPaise * 100 >= limitPaise * Budgets.WARN_PERCENT -> BudgetLevel.WARNING
        else -> BudgetLevel.OK
    }

    /** How full the bar is, from 0 to 1. */
    val fraction: Float get() = if (limitPaise <= 0) 0f else (spentPaise.coerceAtLeast(0).toFloat() / limitPaise).coerceIn(0f, 1f)
}

/** An alert to send now, and the budget row to save it against. */
data class BudgetAlert(val budgetId: String, val categoryId: String?, val level: Int, val text: String)

/** The budget rules of spec 6.1. Pure, so they are tested without a phone. */
object Budgets {
    /** The four quick category chips on the budget screen, always including the chosen one. */
    fun <T> quickChoices(items: List<T>, selected: String?, id: (T) -> String?): List<T> {
        val few = items.take(4)
        val chosen = items.firstOrNull { id(it) == selected } ?: return few
        return if (chosen in few) few else few.take(3) + chosen
    }

    const val WARN_PERCENT = 80
    const val FULL_PERCENT = 100

    /** The ready alert points (spec 10.6), and what every budget starts with. */
    val CHOICES = listOf(50, 75, 80, 90, 100)
    val DEFAULT_POINTS = listOf(80, 100)

    /** Points you type in yourself (spec 11.1): whole percents in this range, at most [MAX_POINTS] per budget. */
    val OWN_RANGE = 1..500
    const val MAX_POINTS = 10

    /** "80,100" as saved, to [80, 100]. Numbers outside [OWN_RANGE] and repeats are dropped; empty text is no alerts. */
    fun decodePoints(text: String): List<Int> =
        text.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in OWN_RANGE }.distinct().sorted()

    fun encodePoints(points: Collection<Int>): String = points.filter { it in OWN_RANGE }.distinct().sorted().joinToString(",")

    /** A typed point: a whole number from 1 to 500, or null. */
    fun parseOwnPoint(text: String): Int? =
        text.trim().takeIf { it.length in 1..3 && it.all(Char::isDigit) }?.toInt()?.takeIf { it in OWN_RANGE }

    fun canAddPoint(points: Collection<Int>): Boolean = points.size < MAX_POINTS

    /** [points] with [point] turned on. One already there adds no second; a full list stays as it is. */
    fun withPoint(points: List<Int>, point: Int): List<Int> =
        if (point in points || !canAddPoint(points)) points else (points + point).sorted()

    /** The chips on a budget's screen: the ready ones, plus the points typed for it, in number order. */
    fun chips(on: Collection<Int>, typed: Collection<Int>): List<Int> = (CHOICES + on + typed).distinct().sorted()

    /** "Alerts at 50%, 90%, 100%" or "No alerts", under each budget. */
    fun pointsText(points: List<Int>): String =
        if (points.isEmpty()) "No alerts" else "Alerts at " + points.sorted().joinToString(", ") { "$it%" }

    /**
     * The Budgets card on Home (spec 11.2): the overall budget first, then the fullest. [onlyAlerting] keeps only
     * budgets past their first alert point (a budget with no alerts never counts).
     */
    fun forHome(statuses: List<BudgetStatus>, onlyAlerting: Boolean): List<BudgetStatus> =
        statuses.filter { !onlyAlerting || reached(it).isNotEmpty() }
            .sortedWith(compareBy<BudgetStatus> { it.categoryId != null }.thenByDescending { it.spentPaise * 1000 / it.limitPaise.coerceAtLeast(1) })

    /** The points [s] has already reached this month. */
    fun reached(s: BudgetStatus, points: Collection<Int> = s.alertPoints): List<Int> =
        points.filter { p -> s.limitPaise > 0 && s.spentPaise * 100 >= s.limitPaise * p }.sorted()
    const val TYPE_EXPENSE = "EXPENSE"
    const val TYPE_REFUND = "REFUND"

    fun monthKey(month: YearMonth): String = month.toString()

    /** The limit that applies in [month] for each budget: the newest row that started on or before it. */
    fun limitsFor(month: YearMonth, rows: List<BudgetLimit>): List<BudgetLimit> {
        val key = monthKey(month)
        return rows.filter { it.effectiveFrom <= key }
            .groupBy { it.categoryId }
            .mapNotNull { (_, list) -> list.maxByOrNull { it.effectiveFrom } }
    }

    /** Your share of expenses minus refunds linked to them, by top-level category. Transfers and debts never count. */
    fun spentByCategory(entries: List<SpendEntry>): Map<String?, Long> =
        entries.mapNotNull { e ->
            when {
                e.type == TYPE_EXPENSE -> e.categoryId to e.mySharePaise
                e.type == TYPE_REFUND && e.refundOfId != null -> e.categoryId to -e.mySharePaise
                else -> null
            }
        }.groupBy({ it.first }, { it.second }).mapValues { (_, v) -> v.sum() }

    /** Every budget for [month], with what was spent. The overall budget (null category) counts all spending. */
    fun statuses(month: YearMonth, rows: List<BudgetLimit>, entries: List<SpendEntry>): List<BudgetStatus> {
        val spent = spentByCategory(entries)
        val all = spent.values.sum()
        return limitsFor(month, rows).map { b ->
            BudgetStatus(b.id, b.categoryId, b.amountPaise, if (b.categoryId == null) all else spent[b.categoryId] ?: 0L, b.alertPoints)
        }
    }

    /**
     * "₹120 a day left for 12 days", counting today. Rounded down to the rupee, so you never read more than is there.
     * Over the limit: "₹300 over".
     */
    fun perDayText(status: BudgetStatus, today: LocalDate): String {
        if (status.leftPaise < 0) return Money.formatList(-status.leftPaise) + " over"
        val days = (YearMonth.from(today).lengthOfMonth() - today.dayOfMonth + 1).toLong()
        val perDay = status.leftPaise / days / 100 * 100
        return Money.formatList(perDay) + " a day left for " + days + (if (days == 1L) " day" else " days")
    }

    /**
     * The alerts to send now. Each budget warns at its own points (spec 10.6; 80% and 100% unless changed), each at
     * most once a month for a category, even if its limit changed ([sent] holds the categories and points already sent
     * this month). Jumping past several points at once sends only the highest, and saves the lower ones too so they
     * never come later.
     */
    fun alertsToSend(statuses: List<BudgetStatus>, sent: Set<Pair<String?, Int>>, names: Map<String?, String>): List<Pair<BudgetAlert, List<Int>>> =
        statuses.mapNotNull { s ->
            val name = names[s.categoryId] ?: return@mapNotNull null
            val levels = reached(s).filter { (s.categoryId to it) !in sent }
            if (levels.isEmpty()) return@mapNotNull null
            val top = levels.max()
            val text = if (top == FULL_PERCENT) {
                "$name: budget used up, " + Money.formatList(s.spentPaise) + " of " + Money.formatList(s.limitPaise)
            } else {
                "$name: $top% of " + Money.formatList(s.limitPaise) + " used (" + Money.formatList(s.spentPaise) + ")"
            }
            BudgetAlert(s.budgetId, s.categoryId, top, text) to levels
        }

    /** Checks a typed limit. A budget of ₹0 is not allowed. */
    fun parseLimit(text: String): Long? = Money.parse(text)?.takeIf { it > 0 }
}
