package com.darsh.expensetracker.feature.planning.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** A savings goal and what has been set aside for it (spec 6.2). */
data class Goal(
    val id: String,
    val name: String,
    val targetPaise: Long,
    val targetDate: LocalDate?,
    val monthlyPlanPaise: Long?,
    val icon: String,
    val color: String,
    val status: String,
    val savedPaise: Long,
    /** Money added this month (taking back doesn't lower it), for safe to spend (spec 6.3). */
    val addedThisMonthPaise: Long = 0,
) {
    val leftPaise: Long get() = (targetPaise - savedPaise).coerceAtLeast(0)
    val fraction: Float get() = if (targetPaise <= 0) 0f else (savedPaise.toFloat() / targetPaise).coerceIn(0f, 1f)
    val percent: Int get() = if (targetPaise <= 0) 0 else ((savedPaise.coerceAtLeast(0) * 100) / targetPaise).toInt().coerceAtMost(100)
    val isActive: Boolean get() = status == Goals.ACTIVE
}

/** The goal rules of spec 6.2. Pure, so they are tested without a phone. */
object Goals {
    const val ACTIVE = "ACTIVE"
    const val DONE = "DONE"
    const val CANCELLED = "CANCELLED"
    private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val MONTH_ONLY = DateTimeFormatter.ofPattern("MMMM")

    /** Months left to save in, counting this month and the target month. 0 when the date has passed. */
    fun monthsLeft(targetDate: LocalDate, today: LocalDate): Long {
        val months = ChronoUnit.MONTHS.between(com.darsh.expensetracker.core.common.PayMonth.of(today), com.darsh.expensetracker.core.common.PayMonth.of(targetDate)) + 1
        return if (targetDate < today) 0 else months
    }

    /** What to set aside each month to reach the target by the date, rounded up to the rupee. Null without a date or when overdue. */
    fun suggestedPlan(targetPaise: Long, savedPaise: Long, targetDate: LocalDate?, today: LocalDate): Long? {
        if (targetDate == null) return null
        val months = monthsLeft(targetDate, today)
        if (months <= 0) return null
        val left = (targetPaise - savedPaise).coerceAtLeast(0)
        val perMonth = (left + months - 1) / months
        return (perMonth + 99) / 100 * 100
    }

    /** "₹10,000 a month gets you there by May" (or "by May 2027" in another year). */
    fun suggestionText(plan: Long, targetDate: LocalDate, today: LocalDate): String {
        val when_ = if (targetDate.year == today.year) targetDate.format(MONTH_ONLY) else targetDate.format(MONTH)
        return Money.formatList(plan) + " a month gets you there by " + when_
    }

    /** One line on how the goal is going. */
    fun statusText(goal: Goal, today: LocalDate): String {
        val date = goal.targetDate
        return when {
            goal.status == DONE -> "Done"
            goal.status == CANCELLED -> "Cancelled"
            goal.savedPaise >= goal.targetPaise -> "Target reached"
            date != null && date < today -> "Overdue"
            date == null -> Money.formatList(goal.leftPaise) + " to go"
            else -> {
                val plan = suggestedPlan(goal.targetPaise, goal.savedPaise, date, today) ?: 0
                val mine = goal.monthlyPlanPaise
                when {
                    mine == null -> suggestionText(plan, date, today)
                    mine >= plan -> "On track for " + date.format(MONTH)
                    else -> "Behind: " + suggestionText(plan, date, today).replaceFirstChar { it.lowercase() }
                }
            }
        }
    }

    /**
     * How long the rest of the goal takes at its monthly plan (spec 6.2):
     * "At ₹5,000 a month: 12 months, around November 2027". This month counts while its plan isn't fully added.
     * Null for finished or reached goals, and for goals with a date but no plan (the suggestion already says when).
     */
    fun timeToReachText(goal: Goal, today: LocalDate): String? {
        if (!goal.isActive || goal.leftPaise <= 0) return null
        val plan = goal.monthlyPlanPaise?.takeIf { it > 0 }
            ?: return if (goal.targetDate == null) "Add a monthly plan to see when you'll reach it" else null
        val thisMonth = YearMonth.from(today)
        val leftThisMonth = (plan - goal.addedThisMonthPaise).coerceAtLeast(0)
        val rest = goal.leftPaise - leftThisMonth
        val prefix = "At " + Money.formatList(plan) + " a month: "
        if (rest <= 0) return prefix + "this month"
        val more = (rest + plan - 1) / plan
        val months = more + (if (leftThisMonth > 0) 1 else 0)
        val finish = thisMonth.plusMonths(more)
        return prefix + months + (if (months == 1L) " month" else " months") + ", around " + finish.format(MONTH)
    }

    /** Checks an amount to take back: no more than is saved. */
    fun canTakeBack(amountPaise: Long, savedPaise: Long): Boolean = amountPaise in 1..savedPaise

    /** After money is added: an active goal that reached its target becomes Done. */
    fun statusAfter(goal: Goal, newSavedPaise: Long): String =
        if (goal.status == ACTIVE && newSavedPaise >= goal.targetPaise) DONE else goal.status

    /** The goal plan still to set aside this month (spec 6.3): the monthly plan minus what was added this month. */
    fun planLeftThisMonth(goal: Goal): Long =
        if (!goal.isActive) 0 else ((goal.monthlyPlanPaise ?: 0) - goal.addedThisMonthPaise).coerceAtLeast(0)
}
