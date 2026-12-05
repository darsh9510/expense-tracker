package com.darsh.expensetracker.feature.reports.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** One day on the calendar (spec 5.6). [shade] is 0 to 1: the day's spending against the month's biggest day. */
data class CalendarDay(val date: LocalDate, val spentPaise: Long, val shade: Float, val isFuture: Boolean)

/** A month for the calendar: weeks from Monday, with null for the days of other months. */
data class CalendarMonth(
    val month: YearMonth,
    val weeks: List<List<CalendarDay?>>,
    val totalPaise: Long,
    val dailyAveragePaise: Long,
)

object SpendingCalendar {
    /** Spending per day of [month], laid out in weeks that start on Monday (spec 5.6). */
    fun month(entries: List<ReportEntry>, month: YearMonth, today: LocalDate): CalendarMonth {
        val byDay = entries.groupBy { it.day }.mapValues { (_, rows) -> maxOf(0L, ReportMath.spent(rows)) }
        val biggest = byDay.filterKeys { YearMonth.from(it) == month }.values.maxOrNull() ?: 0L
        val days = (1..month.lengthOfMonth()).map { d ->
            val date = month.atDay(d)
            val spent = byDay[date] ?: 0L
            CalendarDay(date, spent, if (biggest > 0) spent.toFloat() / biggest else 0f, date.isAfter(today))
        }
        val lead = month.atDay(1).dayOfWeek.value - DayOfWeek.MONDAY.value
        val cells: List<CalendarDay?> = List(lead) { null } + days
        val weeks = cells.chunked(7).map { w -> w + List(7 - w.size) { null } }
        val total = days.sumOf { it.spentPaise }
        val passed = when {
            month.isBefore(YearMonth.from(today)) -> month.lengthOfMonth()
            month == YearMonth.from(today) -> today.dayOfMonth
            else -> 0
        }
        return CalendarMonth(month, weeks, total, if (passed == 0) 0L else total / passed)
    }
}
