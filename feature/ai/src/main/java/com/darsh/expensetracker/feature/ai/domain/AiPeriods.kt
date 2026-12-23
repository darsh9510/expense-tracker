package com.darsh.expensetracker.feature.ai.domain

import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummaryKind
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** The periods a review can cover (spec 8.4), each compared with the period just before it. */
enum class AiPeriodChoice(val label: String) {
    THIS_MONTH("This month so far"),
    LAST_MONTH("Last month"),
    LAST_3_MONTHS("Last 3 months"),
    THIS_YEAR("This year so far"),
    CUSTOM("Custom dates"),
}

object AiPeriods {
    /** A custom review covers at most 3 years, or the summary gets too big (spec 8.4). */
    const val MAX_YEARS = 3L

    private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

    /** The scope for a choice. [CUSTOM] needs [from] and [to]; use [custom] to check them first. */
    fun scope(choice: AiPeriodChoice, today: LocalDate, from: LocalDate? = null, to: LocalDate? = null): AiScope = when (choice) {
        // Months may start on payday (spec 18.1).
        AiPeriodChoice.THIS_MONTH -> {
            val now = com.darsh.expensetracker.core.common.PayMonth.of(today)
            val start = com.darsh.expensetracker.core.common.PayMonth.start(now)
            val prev = now.minusMonths(1)
            val prevStart = com.darsh.expensetracker.core.common.PayMonth.start(prev)
            val prevEnd = minOf(prevStart.plusDays(com.darsh.expensetracker.core.common.PayMonth.dayNumber(today) - 1L), com.darsh.expensetracker.core.common.PayMonth.end(prev))
            AiScope(AiSummaryKind.REPORT, start, today, prevStart, prevEnd, today,
                now.format(MONTH_YEAR) + " so far", "the same days of " + prev.format(MONTH_YEAR))
        }
        AiPeriodChoice.LAST_MONTH -> month(com.darsh.expensetracker.core.common.PayMonth.of(today).minusMonths(1), today)
        AiPeriodChoice.LAST_3_MONTHS -> {
            val last = com.darsh.expensetracker.core.common.PayMonth.of(today).minusMonths(1)
            val first = last.minusMonths(2)
            AiScope(AiSummaryKind.REPORT, com.darsh.expensetracker.core.common.PayMonth.start(first), com.darsh.expensetracker.core.common.PayMonth.end(last), com.darsh.expensetracker.core.common.PayMonth.start(first.minusMonths(3)), com.darsh.expensetracker.core.common.PayMonth.end(first.minusMonths(1)), today,
                first.format(MONTH_YEAR) + " to " + last.format(MONTH_YEAR), "the 3 months before")
        }
        AiPeriodChoice.THIS_YEAR -> {
            val start = today.withDayOfYear(1)
            AiScope(AiSummaryKind.REPORT, start, today, start.minusYears(1), today.minusYears(1), today,
                "${today.year} so far", "the same days of ${today.year - 1}")
        }
        AiPeriodChoice.CUSTOM -> {
            val s = requireNotNull(from)
            val e = requireNotNull(to)
            val days = ChronoUnit.DAYS.between(s, e) + 1
            AiScope(AiSummaryKind.REPORT, s, e, s.minusDays(days), s.minusDays(1), today,
                s.format(DAY) + " to " + e.format(DAY), "the $days days before")
        }
    }

    /** A whole month, compared with the month before: the automatic review (spec 8.3) and "Last month". */
    fun month(month: YearMonth, today: LocalDate): AiScope {
        val before = month.minusMonths(1)
        return AiScope(AiSummaryKind.REPORT, com.darsh.expensetracker.core.common.PayMonth.start(month), com.darsh.expensetracker.core.common.PayMonth.end(month), com.darsh.expensetracker.core.common.PayMonth.start(before), com.darsh.expensetracker.core.common.PayMonth.end(before), today,
            month.format(MONTH_YEAR), before.format(MONTH_YEAR))
    }

    /** Null when the dates are fine, or the message to show. */
    fun customProblem(from: LocalDate, to: LocalDate): String? = when {
        to.isBefore(from) -> "The end can't be before the start."
        to.isAfter(from.plusYears(MAX_YEARS).minusDays(1)) -> "Pick at most 3 years. Longer periods make the summary too big."
        else -> null
    }
}
