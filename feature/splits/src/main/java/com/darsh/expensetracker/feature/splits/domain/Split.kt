package com.darsh.expensetracker.feature.splits.domain

import com.darsh.expensetracker.core.common.Money

/** The four ways to split a bill (spec 3.3), as stored in `splits.method`. */
enum class SplitMethod(val label: String) {
    EQUAL("Equally"),
    EXACT("Exact amounts"),
    SHARES("Shares"),
    PERCENT("Percent");

    companion object {
        fun from(value: String): SplitMethod = entries.firstOrNull { it.name == value } ?: EQUAL
    }
}

/**
 * One person in a split. [personId] null is you. [value] is what was typed, in hundredths:
 * exact amounts in paise, shares ×100 (2 shares = 200), percent ×100 (50% = 5000). Unused for Equally.
 */
data class SplitPart(val personId: String?, val value: Long = 0)

/**
 * A whole split as saved: the method, the people in order (spare paise go to the first),
 * who paid ([paidBy] null is you, spec 3.4) and the event it belongs to (spec 3.5).
 */
data class SplitPlan(
    val method: SplitMethod,
    val parts: List<SplitPart>,
    val paidBy: String? = null,
    val eventId: String? = null,
) {
    val people: List<String> get() = parts.mapNotNull { it.personId }
    val includesMe: Boolean get() = parts.any { it.personId == null }
}

/** The split rules (specs 3.3 and 3.4). All amounts are whole paise and always add up to the bill. */
object Splits {

    /** Each part's amount, in the same order as [SplitPlan.parts]. */
    fun amounts(totalPaise: Long, plan: SplitPlan): List<Long> = when (plan.method) {
        SplitMethod.EXACT -> plan.parts.map { it.value }
        SplitMethod.EQUAL -> allocate(totalPaise, plan.parts.map { 1L })
        SplitMethod.SHARES, SplitMethod.PERCENT -> allocate(totalPaise, plan.parts.map { it.value })
    }

    /**
     * Divides [totalPaise] by [weights]. Each gets its rounded-down part; the spare paise then go
     * one each to the first people, so ₹100 three ways is ₹33.34, ₹33.33, ₹33.33.
     */
    fun allocate(totalPaise: Long, weights: List<Long>): List<Long> {
        val sum = weights.sum()
        if (sum <= 0) return weights.map { 0L }
        val base = weights.map { w -> (totalPaise.toBigInteger() * w.toBigInteger() / sum.toBigInteger()).toLong() }.toMutableList()
        var spare = totalPaise - base.sum()
        var i = 0
        while (spare > 0 && weights.any { it > 0 }) {
            if (weights[i % weights.size] > 0) {
                base[i % weights.size] += 1
                spare--
            }
            i++
        }
        return base
    }

    /** Your part of the bill (0 when you only paid for others). */
    fun myShare(totalPaise: Long, plan: SplitPlan): Long {
        val i = plan.parts.indexOfFirst { it.personId == null }
        return if (i < 0) 0 else amounts(totalPaise, plan)[i]
    }

    /** Why the split can't be saved yet, or null when it can. */
    fun error(totalPaise: Long, plan: SplitPlan): String? {
        val others = plan.people
        val methodError = when {
            others.isEmpty() -> "Pick at least one person to split with."
            others.size != others.distinct().size -> "Someone is in the split twice."
            plan.parts.any { it.value < 0 } -> "Amounts can't be below zero."
            plan.method == SplitMethod.EXACT -> leftText(totalPaise - plan.parts.sumOf { it.value }) { Money.formatList(it) }
            plan.method == SplitMethod.PERCENT -> leftText(10_000 - plan.parts.sumOf { it.value }) { percentText(it) }
            plan.method == SplitMethod.SHARES && plan.parts.any { it.value == 0L } -> "Give everyone at least some share, or take them out."
            else -> null
        }
        return methodError ?: if (plan.paidBy != null && myShare(totalPaise, plan) == 0L) {
            "Your share is ₹0, so there's nothing for you to record."
        } else {
            null
        }
    }

    /** "₹200 left to assign" or "₹50 more than the bill" (or the same in percent). */
    private fun leftText(left: Long, show: (Long) -> String): String? = when {
        left > 0 -> "${show(left)} left to assign"
        left < 0 -> "${show(-left)} more than the bill"
        else -> null
    }

    /** 5000 as "50%", 3333 as "33.33%". */
    fun percentText(hundredths: Long): String {
        val whole = hundredths / 100
        val rest = hundredths % 100
        return if (rest == 0L) "$whole%" else "$whole.${rest.toString().padStart(2, '0').trimEnd('0')}%"
    }

    /**
     * The ledger lines a split bill writes (spec 3.2). When you paid, each other person owes you their part.
     * When someone else paid, only your part is tracked: you owe it to them (spec 3.4).
     */
    fun lines(totalPaise: Long, plan: SplitPlan, date: String, note: String?): List<LedgerLine> {
        val amounts = amounts(totalPaise, plan)
        return if (plan.paidBy == null) {
            plan.parts.zip(amounts).filter { it.first.personId != null }
                .map { (part, paise) -> LedgerLine(part.personId!!, paise, LedgerKind.SPLIT, date, note, plan.eventId) }
        } else {
            listOf(LedgerLine(plan.paidBy, -myShare(totalPaise, plan), LedgerKind.SPLIT, date, note, plan.eventId))
        }
    }

    /**
     * A refund of a split bill is split the same way as the bill (Darsh, 5 December 2026): each part in
     * proportion to what they had on the bill. Returns your part and the ledger lines that take back what
     * the others owe (or, on a bill someone else paid, what you now owe them from the money you got back).
     */
    fun refund(refundPaise: Long, billPaise: Long, bill: SplitPlan, date: String, note: String?): Pair<Long, List<LedgerLine>> {
        val parts = allocate(refundPaise, amounts(billPaise, bill))
        val mine = bill.parts.indexOfFirst { it.personId == null }.let { if (it < 0) 0 else parts[it] }
        val lines = if (bill.paidBy == null) {
            bill.parts.zip(parts).filter { it.first.personId != null && it.second != 0L }
                .map { (part, paise) -> LedgerLine(part.personId!!, -paise, LedgerKind.SPLIT, date, note, bill.eventId) }
        } else {
            listOf(LedgerLine(bill.paidBy, -(refundPaise - mine), LedgerKind.SPLIT, date, note, bill.eventId))
        }
        return mine to lines.filter { it.amountPaise != 0L }
    }
}
