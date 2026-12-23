package com.darsh.expensetracker.feature.reports.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * One day on the calendar (spec 5.6). [shade] is 0 to 1: the day's spending against the month's biggest day.
 * [noSpend]: a finished day with no spending, from the first entry on (spec 12.2).
 */
data class CalendarDay(val date: LocalDate, val spentPaise: Long, val shade: Float, val isFuture: Boolean, val noSpend: Boolean = false)

/** A month for the calendar: weeks from Monday, with null for the days of other months. */
data class CalendarMonth(
    val month: YearMonth,
    val weeks: List<List<CalendarDay?>>,
    val totalPaise: Long,
    val dailyAveragePaise: Long,
    /** No-spend days in the month (spec 12.2). */
    val noSpendDays: Int = 0,
    /** The days that could be no-spend days: finished, and from the first entry on. */
    val countedDays: Int = 0,
)

object SpendingCalendar {
    /** Spending per day of [month], laid out in weeks that start on Monday (spec 5.6). */
    fun month(entries: List<ReportEntry>, month: YearMonth, today: LocalDate, firstDate: LocalDate? = null): CalendarMonth {
        val byDay = entries.groupBy { it.day }.mapValues { (_, rows) -> maxOf(0L, ReportMath.spent(rows)) }
        val spentOn = NoSpend.daysWithSpending(entries)
        // A month may start on payday (spec 18.1): the calendar shows its dates, across two calendar months.
        val first = com.darsh.expensetracker.core.common.PayMonth.start(month)
        val last = com.darsh.expensetracker.core.common.PayMonth.end(month)
        val biggest = byDay.filterKeys { it in first..last }.values.maxOrNull() ?: 0L
        val days = (0 until com.darsh.expensetracker.core.common.PayMonth.length(month)).map { i ->
            val date = first.plusDays(i.toLong())
            val spent = byDay[date] ?: 0L
            CalendarDay(date, spent, if (biggest > 0) spent.toFloat() / biggest else 0f, date.isAfter(today),
                noSpend = NoSpend.counts(date, today, firstDate) && date !in spentOn)
        }
        val lead = first.dayOfWeek.value - DayOfWeek.MONDAY.value
        val cells: List<CalendarDay?> = List(lead) { null } + days
        val weeks = cells.chunked(7).map { w -> w + List(7 - w.size) { null } }
        val total = days.sumOf { it.spentPaise }
        val passed = days.count { !it.date.isAfter(today) }
        return CalendarMonth(
            month, weeks, total, if (passed == 0) 0L else total / passed,
            noSpendDays = days.count { it.noSpend },
            countedDays = days.count { NoSpend.counts(it.date, today, firstDate) },
        )
    }
}

/** No-spend days (spec 12.2). */
object NoSpend {
    /**
     * Days with any spending: your share of an expense above ₹0. A refund doesn't undo the shopping trip,
     * and income, transfers, card payments, loans and settle ups are never spending.
     */
    fun daysWithSpending(entries: List<ReportEntry>): Set<LocalDate> =
        entries.filter { it.type == ReportEntry.TYPE_EXPENSE && it.mySharePaise > 0 }.map { it.day }.toSet()

    /** Whether [date] can be a no-spend day: a finished day (never today), on or after the first ever entry. */
    fun counts(date: LocalDate, today: LocalDate, firstDate: LocalDate?): Boolean =
        firstDate != null && !date.isBefore(firstDate) && date.isBefore(today)

    /**
     * "No-spend days: 6 of 11 so far" for the current month, "No-spend days: 9 of 30" for a past one.
     * With a filter, [without] names it: "Days without Food: 6 of 11 so far". Null when no day can count yet.
     */
    fun line(m: CalendarMonth, today: LocalDate, without: String? = null): String? {
        if (m.countedDays == 0) return null
        val label = if (without == null) "No-spend days" else "Days without $without"
        val soFar = if (m.month == com.darsh.expensetracker.core.common.PayMonth.of(today)) " so far" else ""
        return "$label: ${m.noSpendDays} of ${m.countedDays}$soFar"
    }
}
