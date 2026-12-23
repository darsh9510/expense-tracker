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
    /** Whether what's left carries into next month (spec 14.2). */
    val carryOver: Boolean = false,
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
    /** The budget's own amount, before any carry (spec 14.2). [limitPaise] is this plus [carryPaise], never below 0. */
    val plainPaise: Long = limitPaise,
    /** What came in from last month: positive when underspent, negative when overspent (spec 14.2). */
    val carryPaise: Long = 0,
    /** Whether carry-over is on this month (spec 14.2). */
    val carryOver: Boolean = false,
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

    /**
     * Every budget for [month], with what was spent. The overall budget (null category) counts all spending.
     * [earlier] holds the entries of past months, by month, for carry-over (spec 14.2); only the months a carry
     * reaches back to are needed.
     */
    fun statuses(
        month: YearMonth,
        rows: List<BudgetLimit>,
        entries: List<SpendEntry>,
        earlier: Map<YearMonth, List<SpendEntry>> = emptyMap(),
    ): List<BudgetStatus> {
        val spent = spentByCategory(entries)
        val all = spent.values.sum()
        val pastSpent = earlier.mapValues { (_, list) -> spentByCategory(list) }
        return limitsFor(month, rows).map { b ->
            val own = rows.filter { it.categoryId == b.categoryId }
            val carry = carryInto(month, own) { m ->
                val byCat = pastSpent[m].orEmpty()
                if (b.categoryId == null) byCat.values.sum() else byCat[b.categoryId] ?: 0L
            }
            BudgetStatus(
                b.id, b.categoryId, withCarry(b.amountPaise, carry), if (b.categoryId == null) all else spent[b.categoryId] ?: 0L,
                b.alertPoints, plainPaise = b.amountPaise, carryPaise = carry, carryOver = b.carryOver,
            )
        }
    }

    /** At most this many months back for a carry (ten years), so a long chain stays quick. */
    const val CARRY_MONTHS_BACK = 120

    /** A month's amount with its carry: never below ₹0 (spec 14.2). */
    fun withCarry(plainPaise: Long, carryPaise: Long): Long = (plainPaise + carryPaise).coerceAtLeast(0)

    private fun carryOn(month: YearMonth, rows: List<BudgetLimit>): BudgetLimit? =
        limitsFor(month, rows).firstOrNull()?.takeIf { it.carryOver }

    /**
     * What one budget ([rows] are its rows) carries into [month] (spec 14.2): last month's amount, with its own carry,
     * minus what was spent then. It builds up month after month while carry-over stays on; a month whose previous
     * month had it off (or no budget) starts again from nothing. [spentIn] gives a past month's spending.
     */
    fun carryInto(month: YearMonth, rows: List<BudgetLimit>, spentIn: (YearMonth) -> Long): Long {
        if (carryOn(month, rows) == null) return 0
        var start = month
        var steps = 0
        while (steps < CARRY_MONTHS_BACK && carryOn(start.minusMonths(1), rows) != null) {
            start = start.minusMonths(1)
            steps++
        }
        var carry = 0L
        var m = start
        while (m < month) {
            val plain = carryOn(m, rows)!!.amountPaise
            carry = withCarry(plain, carry) - spentIn(m)
            m = m.plusMonths(1)
        }
        return carry
    }

    /** The first month whose spending any carry this [month] could need (spec 14.2), or [month] itself when none. */
    fun carryStart(month: YearMonth, rows: List<BudgetLimit>): YearMonth =
        rows.groupBy { it.categoryId }.values.minOfOrNull { own ->
            var start = month
            var steps = 0
            if (carryOn(month, own) != null) {
                while (steps < CARRY_MONTHS_BACK && carryOn(start.minusMonths(1), own) != null) {
                    start = start.minusMonths(1)
                    steps++
                }
            }
            start
        } ?: month

    /**
     * "₹5,000 + ₹1,200 carried = ₹6,200" or "₹5,000 − ₹800 carried = ₹4,200" (spec 14.2). Null when nothing carried.
     */
    fun carryText(s: BudgetStatus): String? {
        if (s.carryPaise == 0L) return null
        val sign = if (s.carryPaise > 0) " + " else " − "
        val carry = if (s.carryPaise > 0) s.carryPaise else -s.carryPaise
        return Money.formatList(s.plainPaise) + sign + Money.formatList(carry) + " carried = " + Money.formatList(s.limitPaise)
    }

    /** How much of the overall budget the category budgets take up (spec 18.3). [over] when they add up to more. */
    data class OverallShare(val text: String, val over: Boolean)

    /**
     * The line under the overall budget (spec 18.3), from each budget's own amount (before any carry). Null without an
     * overall budget. "Category budgets: ₹18,000 of ₹25,000 · ₹7,000 for everything else", or, when they add up to more,
     * "Category budgets add up to ₹27,000, ₹2,000 more than the overall ₹25,000".
     */
    fun overallShare(statuses: List<BudgetStatus>): OverallShare? {
        val overall = statuses.firstOrNull { it.categoryId == null } ?: return null
        val categories = statuses.filter { it.categoryId != null }
        if (categories.isEmpty()) return OverallShare("No category budgets yet", over = false)
        val total = categories.sumOf { it.plainPaise }
        val all = overall.plainPaise
        return if (total <= all) {
            OverallShare("Category budgets: ${Money.formatList(total)} of ${Money.formatList(all)} · ${Money.formatList(all - total)} for everything else", over = false)
        } else {
            OverallShare("Category budgets add up to ${Money.formatList(total)}, ${Money.formatList(total - all)} more than the overall ${Money.formatList(all)}", over = true)
        }
    }

    /** For the overall budget's form (spec 18.3): "Your category budgets add up to ₹18,000", or null with none. */
    fun categoriesTotalText(statuses: List<BudgetStatus>): String? =
        statuses.filter { it.categoryId != null }.takeIf { it.isNotEmpty() }?.let { "Your category budgets add up to ${Money.formatList(it.sumOf { s -> s.plainPaise })}" }

    /**
     * "₹120 a day left for 12 days", counting today. Rounded down to the rupee, so you never read more than is there.
     * Over the limit: "₹300 over".
     */
    fun perDayText(status: BudgetStatus, today: LocalDate): String {
        if (status.leftPaise < 0) return Money.formatList(-status.leftPaise) + " over"
        val days = com.darsh.expensetracker.core.common.PayMonth.daysLeft(today).toLong()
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
            // Says what happened, never scolds (spec 17.4).
            val text = if (top == FULL_PERCENT) {
                "$name has used all of its " + Money.formatList(s.limitPaise) + " budget (" + Money.formatList(s.spentPaise) + " spent)"
            } else {
                "$name has used $top% of its " + Money.formatList(s.limitPaise) + " budget (" + Money.formatList(s.spentPaise) + " spent)"
            }
            BudgetAlert(s.budgetId, s.categoryId, top, text) to levels
        }

    /** Checks a typed limit. A budget of ₹0 is not allowed. */
    fun parseLimit(text: String): Long? = Money.parse(text)?.takeIf { it > 0 }
}
