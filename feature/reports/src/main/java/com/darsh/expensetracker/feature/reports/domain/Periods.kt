package com.darsh.expensetracker.feature.reports.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** The kinds of report period (spec 5.1). */
enum class PeriodKind(val label: String) { WEEK("Week"), MONTH("Month"), YEAR("Year"), CUSTOM("Custom") }

/** A report period: [start] to [end], both days included. */
data class Period(val kind: PeriodKind, val start: LocalDate, val end: LocalDate) {

    /** How many days it covers. */
    val days: Long get() = ChronoUnit.DAYS.between(start, end) + 1

    /** The period just before, of the same kind. A custom range gives the same number of days just before its start. */
    fun previous(): Period = when (kind) {
        PeriodKind.WEEK -> Period(kind, start.minusWeeks(1), end.minusWeeks(1))
        PeriodKind.MONTH -> of(kind, start.minusMonths(1))
        PeriodKind.YEAR -> of(kind, start.minusYears(1))
        PeriodKind.CUSTOM -> Period(kind, start.minusDays(days), start.minusDays(1))
    }

    /** The period just after. */
    fun next(): Period = when (kind) {
        PeriodKind.WEEK -> Period(kind, start.plusWeeks(1), end.plusWeeks(1))
        PeriodKind.MONTH -> of(kind, start.plusMonths(1))
        PeriodKind.YEAR -> of(kind, start.plusYears(1))
        PeriodKind.CUSTOM -> Period(kind, end.plusDays(1), end.plusDays(days))
    }

    operator fun contains(date: LocalDate): Boolean = date in start..end

    /** True while today is inside it, so it isn't finished yet. */
    fun isCurrent(today: LocalDate): Boolean = today in this

    /** The next arrow is off once the next period would start after today. */
    fun hasNext(today: LocalDate): Boolean = !next().start.isAfter(today)

    /** "December 2026", "30 Nov – 6 Dec 2026", "2026", "1 – 10 Dec 2026". */
    fun label(): String = when (kind) {
        // A month may start on payday (spec 18.1): it's named by the month holding most of its days.
        PeriodKind.MONTH -> com.darsh.expensetracker.core.common.PayMonth.of(start).format(MONTH_YEAR)
        PeriodKind.YEAR -> start.year.toString()
        PeriodKind.WEEK, PeriodKind.CUSTOM -> rangeLabel(start, end)
    }

    /** How the period before is named in a comparison: "last week", "November", "2025", "the 10 days before". */
    fun previousName(): String = when (kind) {
        PeriodKind.WEEK -> "last week"
        PeriodKind.MONTH -> com.darsh.expensetracker.core.common.PayMonth.of(previous().start).let { p -> p.format(if (p.year == com.darsh.expensetracker.core.common.PayMonth.of(start).year) MONTH_ONLY else MONTH_YEAR) }
        PeriodKind.YEAR -> previous().start.year.toString()
        PeriodKind.CUSTOM -> if (days == 1L) "the day before" else "the $days days before"
    }

    /** "so far this month" while the period is still running. */
    fun soFarText(): String = when (kind) {
        PeriodKind.WEEK -> "so far this week"
        PeriodKind.MONTH -> "so far this month"
        PeriodKind.YEAR -> "so far this year"
        PeriodKind.CUSTOM -> "so far"
    }

    companion object {
        /** The longest custom range: 5 years. */
        const val MAX_CUSTOM_YEARS = 5L

        private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy")
        private val MONTH_ONLY = DateTimeFormatter.ofPattern("MMMM")
        private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM")
        private val DAY_MONTH_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy")

        /** The period of [kind] that holds [date]. Weeks run Monday to Sunday. [kind] CUSTOM gives that one day. */
        fun of(kind: PeriodKind, date: LocalDate): Period = when (kind) {
            PeriodKind.WEEK -> {
                val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                Period(kind, monday, monday.plusDays(6))
            }
            PeriodKind.MONTH -> com.darsh.expensetracker.core.common.PayMonth.of(date).let { Period(kind, com.darsh.expensetracker.core.common.PayMonth.start(it), com.darsh.expensetracker.core.common.PayMonth.end(it)) }
            PeriodKind.YEAR -> Period(kind, date.withDayOfYear(1), date.withDayOfYear(date.lengthOfYear()))
            PeriodKind.CUSTOM -> Period(kind, date, date)
        }

        /** The last [count] weeks up to this one, oldest first, for the week wheel (D-34). */
        fun recentWeeks(today: LocalDate, count: Int = 104): List<Period> {
            val now = of(PeriodKind.WEEK, today)
            return (count - 1 downTo 0).map { back -> of(PeriodKind.WEEK, now.start.minusWeeks(back.toLong())) }
        }

        /** A custom range, or an error to show. */
        fun custom(start: LocalDate, end: LocalDate): Result<Period> = when {
            end.isBefore(start) -> Result.failure(IllegalArgumentException("The end can't be before the start."))
            end.isAfter(start.plusYears(MAX_CUSTOM_YEARS).minusDays(1)) -> Result.failure(IllegalArgumentException("Pick at most 5 years."))
            else -> Result.success(Period(PeriodKind.CUSTOM, start, end))
        }

        fun rangeLabel(start: LocalDate, end: LocalDate): String = when {
            start == end -> start.format(DAY_MONTH_YEAR)
            start.year != end.year -> start.format(DAY_MONTH_YEAR) + " – " + end.format(DAY_MONTH_YEAR)
            start.month == end.month -> "${start.dayOfMonth} – " + end.format(DAY_MONTH_YEAR)
            else -> start.format(DAY_MONTH) + " – " + end.format(DAY_MONTH_YEAR)
        }
    }
}
