package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

enum class Frequency(val label: String, val unit: String) {
    DAILY("Daily", "day"), WEEKLY("Weekly", "week"), MONTHLY("Monthly", "month"), YEARLY("Yearly", "year");

    companion object {
        fun from(value: String): Frequency = entries.firstOrNull { it.name == value } ?: MONTHLY
    }
}

/** AUTO adds the entry by itself; REMIND shows a notification that opens the filled-in entry. */
enum class RecurringMode(val label: String) {
    AUTO("Add automatically"), REMIND("Remind me");

    companion object {
        fun from(value: String): RecurringMode = entries.firstOrNull { it.name == value } ?: AUTO
    }
}

/**
 * A rule such as "₹50,000 salary into HDFC on the 1st of every month" (spec 2.7).
 * [weekDays] are for weekly rules, [dayOfMonth] for monthly and yearly ones (31 means the last day in shorter months).
 * [nextDate] is the next date an entry is due. Dates are "yyyy-MM-dd".
 */
data class RecurringRule(
    val id: String,
    val name: String,
    val draft: EntryDraft,
    val frequency: Frequency,
    val interval: Int,
    val weekDays: Set<DayOfWeek>,
    val dayOfMonth: Int?,
    val startDate: String,
    val endDate: String?,
    val nextDate: String,
    val mode: RecurringMode,
    val isPaused: Boolean,
)

/** The schedule rules: when a rule is due, and how many entries a catch-up creates. */
object Recurring {

    /** Weekly days are kept in `day_of_week` as one number: Monday adds 1, Tuesday 2, Wednesday 4 ... Sunday 64 (D-15). */
    fun encodeDays(days: Set<DayOfWeek>): Int? = if (days.isEmpty()) null else days.sumOf { 1 shl (it.value - 1) }

    fun decodeDays(value: Int?): Set<DayOfWeek> =
        if (value == null) emptySet() else DayOfWeek.entries.filter { value and (1 shl (it.value - 1)) != 0 }.toSet()

    /** [dayOfMonth] in [month], or the month's last day when the month is shorter (31 → 30 April, 28 or 29 February). */
    fun dayIn(month: YearMonth, dayOfMonth: Int): LocalDate = month.atDay(dayOfMonth.coerceAtMost(month.lengthOfMonth()))

    private fun monthDay(rule: RecurringRule): Int = rule.dayOfMonth ?: LocalDate.parse(rule.startDate).dayOfMonth

    private fun weekDays(rule: RecurringRule): Set<DayOfWeek> =
        rule.weekDays.ifEmpty { setOf(LocalDate.parse(rule.startDate).dayOfWeek) }

    private fun mondayOf(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** The first date the rule makes an entry: its start date or the first matching day after it. */
    fun firstDate(rule: RecurringRule): LocalDate {
        val start = LocalDate.parse(rule.startDate)
        val n = rule.interval.coerceAtLeast(1).toLong()
        return when (rule.frequency) {
            Frequency.DAILY -> start
            Frequency.WEEKLY -> {
                val days = weekDays(rule)
                generateSequence(mondayOf(start)) { it.plusWeeks(n) }
                    .flatMap { monday -> DayOfWeek.entries.filter { it in days }.map { monday.plusDays(it.value - 1L) }.asSequence() }
                    .first { !it.isBefore(start) }
            }
            Frequency.MONTHLY -> generateSequence(YearMonth.from(start)) { it.plusMonths(n) }
                .map { dayIn(it, monthDay(rule)) }.first { !it.isBefore(start) }
            Frequency.YEARLY -> generateSequence(YearMonth.from(start)) { it.plusYears(n) }
                .map { dayIn(it, monthDay(rule)) }.first { !it.isBefore(start) }
        }
    }

    /** The next date after [date], which must itself be one of the rule's dates. */
    fun following(rule: RecurringRule, date: LocalDate): LocalDate {
        val n = rule.interval.coerceAtLeast(1).toLong()
        return when (rule.frequency) {
            Frequency.DAILY -> date.plusDays(n)
            Frequency.WEEKLY -> {
                val days = DayOfWeek.entries.filter { it in weekDays(rule) }
                days.firstOrNull { it > date.dayOfWeek }?.let { mondayOf(date).plusDays(it.value - 1L) }
                    ?: mondayOf(date).plusWeeks(n).plusDays(days.first().value - 1L)
            }
            Frequency.MONTHLY -> dayIn(YearMonth.from(date).plusMonths(n), monthDay(rule))
            Frequency.YEARLY -> dayIn(YearMonth.from(date).plusYears(n), monthDay(rule))
        }
    }

    /** Whether the rule has ended by [date]: after its end date, an entry is never made. */
    private fun ended(rule: RecurringRule, date: LocalDate): Boolean = rule.endDate?.let { date.isAfter(LocalDate.parse(it)) } ?: false

    /**
     * The entries due up to [today], each once, and the next date to store (spec 2.7).
     * A paused rule makes nothing. After 10 days off, a daily rule makes exactly 10.
     */
    fun due(rule: RecurringRule, today: LocalDate): Pair<List<LocalDate>, LocalDate> {
        var next = LocalDate.parse(rule.nextDate)
        if (rule.isPaused) return emptyList<LocalDate>() to next
        val dates = mutableListOf<LocalDate>()
        while (!next.isAfter(today) && !ended(rule, next)) {
            dates += next
            next = following(rule, next)
        }
        return dates to next
    }

    /** The next date to show in the list, or null when the rule has ended. */
    fun upcoming(rule: RecurringRule): LocalDate? = LocalDate.parse(rule.nextDate).takeIf { !ended(rule, it) }

    fun nameError(name: String): String? = when {
        name.isBlank() -> "Give the rule a name."
        name.trim().length > 40 -> "Keep the name under 40 letters."
        else -> null
    }

    /** Problems with the schedule, or null when it's fine. */
    fun scheduleError(rule: RecurringRule): String? = when {
        rule.mode == RecurringMode.AUTO && rule.draft.amountPaise == null ->
            "Entries added by themselves need an amount. Add one to the entry, or pick Remind me."
        rule.interval < 1 -> "Repeat every 1 or more."
        rule.interval > 99 -> "Repeat every 99 or fewer."
        rule.frequency == Frequency.WEEKLY && rule.weekDays.isEmpty() -> "Pick at least one day of the week."
        rule.dayOfMonth != null && rule.dayOfMonth !in 1..31 -> "Pick a date from 1 to 31."
        rule.endDate != null && LocalDate.parse(rule.endDate).isBefore(LocalDate.parse(rule.startDate)) -> "The end date is before the start date."
        else -> null
    }

    /** "Every month on the 1st", "Every 2 weeks on Mon, Thu", "Every day", "Every year on 5 Mar". */
    fun describe(rule: RecurringRule): String {
        val every = if (rule.interval == 1) "Every ${rule.frequency.unit}" else "Every ${rule.interval} ${rule.frequency.unit}s"
        return when (rule.frequency) {
            Frequency.DAILY -> every
            Frequency.WEEKLY -> "$every on " + DayOfWeek.entries.filter { it in weekDays(rule) }.joinToString(", ") { SHORT_DAY[it.value - 1] }
            Frequency.MONTHLY -> "$every on the " + ordinal(monthDay(rule))
            Frequency.YEARLY -> "$every on " + LocalDate.parse(rule.startDate).withDayOfMonth(1)
                .let { dayIn(YearMonth.from(it), monthDay(rule)) }.format(DateTimeFormatter.ofPattern("d MMM"))
        }
    }

    /** The rule's title in lists: its name and amount. */
    fun title(rule: RecurringRule): String = rule.draft.amountPaise?.let { "${rule.name} · ${Money.formatList(it)}" } ?: rule.name

    fun ordinal(n: Int): String = n.toString() + when {
        n in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    } + if (n >= 29) " (or the last day)" else ""

    /**
     * For a rule made from an entry already saved on [entryDate]: the next date after it, so that
     * entry isn't made a second time.
     */
    fun nextAfterExisting(rule: RecurringRule, entryDate: LocalDate): LocalDate {
        var d = firstDate(rule)
        while (!d.isAfter(entryDate)) d = following(rule, d)
        return d
    }

    private val SHORT_DAY = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
}
