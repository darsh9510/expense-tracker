package com.darsh.expensetracker.feature.reports.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Your year in review (spec 18.5): a few pages, one idea each. Calendar years, January to December, whatever the
 * month start day. Wording says what happened and never scolds (spec 17.4). Plain Kotlin, tested without a phone.
 */
object YearReview {
    /** One page: a small heading, the big line, and a few lines under it. */
    data class Page(val key: String, val heading: String, val big: String, val lines: List<String> = emptyList())

    /** Below this many entries the year is too thin for the detail pages (top categories, months, days). */
    const val DETAIL_FROM = 10

    /** "Your 2026 in review", or "Your 2026 so far" for the year still running. */
    fun title(year: Int, today: LocalDate): String = if (year >= today.year) "Your $year so far" else "Your $year in review"

    /** The calendar year as a report period, so the totals match Reports' Year. */
    fun period(year: Int): Period = Period(PeriodKind.YEAR, LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31))

    /** The Home line shows through January, for last year, until closed for that year. */
    fun showHomeLine(today: LocalDate, hiddenYear: Int?, hasEntriesLastYear: Boolean): Boolean =
        today.month == Month.JANUARY && hasEntriesLastYear && hiddenYear != today.year - 1

    fun homeLine(today: LocalDate): String = "Your ${today.year - 1} in review is ready"

    /**
     * The pages for [year] from all entries (they are filtered to the year here). [bankChargeTagId] picks out bank
     * charges (spec 18.4). Pages with nothing to show are left out; an empty year gives no pages.
     */
    fun pages(
        year: Int,
        all: List<ReportEntry>,
        categories: Map<String, CategoryInfo>,
        today: LocalDate,
        firstEntry: LocalDate?,
        bankChargeTagId: String? = null,
    ): List<Page> {
        val period = period(year)
        val entries = ReportMath.inPeriod(all, period)
        if (entries.isEmpty()) return emptyList()
        val spent = ReportMath.spent(entries)
        val earned = ReportMath.income(entries)
        val soFar = year >= today.year
        val inYear = if (soFar) " so far" else ""
        val detail = entries.size >= DETAIL_FROM
        return buildList {
            add(Page("totals", "$year$inYear", "Spent ${Money.formatList(spent)}", listOf("Earned ${Money.formatList(earned)}")))
            if (detail) topCategories(entries, categories)?.let(::add)
            if (detail) months(year, entries, today, firstEntry)?.let(::add)
            if (detail) days(year, entries, today, firstEntry)?.let(::add)
            add(kept(earned, spent))
            BankChargesLine.of(entries, bankChargeTagId)?.let { b ->
                add(Page("charges", "Bank charges", Money.formatList(b.totalPaise), listOf("${b.count} ${if (b.count == 1) "charge" else "charges"} this year")))
            }
        }
    }

    private fun topCategories(entries: List<ReportEntry>, categories: Map<String, CategoryInfo>): Page? {
        val top = Breakdown.lines(entries, emptyList(), categories).filter { it.paise > 0 }.take(3)
        if (top.isEmpty()) return null
        return Page("categories", "Where it went", top.first().name, top.map { "${it.name}: ${Money.formatList(it.paise)} · ${it.percent}%" })
    }

    /** Biggest and quietest month, among the months that have started, from the first entry on. Needs two. */
    private fun months(year: Int, entries: List<ReportEntry>, today: LocalDate, firstEntry: LocalDate?): Page? {
        val from = maxOf(YearMonth.of(year, 1), firstEntry?.let(YearMonth::from) ?: YearMonth.of(year, 1))
        val to = minOf(YearMonth.of(year, 12), YearMonth.from(today))
        if (from.isAfter(to)) return null
        val months = generateSequence(from) { it.plusMonths(1) }.takeWhile { !it.isAfter(to) }.toList()
        if (months.size < 2) return null
        val spentBy = months.associateWith { m -> ReportMath.spent(entries.filter { YearMonth.from(it.day) == m }) }
        val big = spentBy.maxByOrNull { it.value }!!
        val quiet = spentBy.minByOrNull { it.value }!!
        return Page(
            "months", "Biggest month", name(big.key),
            listOf("${name(big.key)}: ${Money.formatList(big.value)}", "Quietest: ${name(quiet.key)}, ${Money.formatList(quiet.value)}"),
        )
    }

    /** No-spend days (spec 12.2) and the longest run of days with an entry. */
    private fun days(year: Int, entries: List<ReportEntry>, today: LocalDate, firstEntry: LocalDate?): Page? {
        val counted = generateSequence(LocalDate.of(year, 1, 1)) { it.plusDays(1) }
            .takeWhile { it.year == year && it.isBefore(today) }
            .filter { NoSpend.counts(it, today, firstEntry) }.toList()
        if (counted.isEmpty()) return null
        val spending = NoSpend.daysWithSpending(entries)
        val noSpend = counted.count { it !in spending }
        val logged = entries.map { LocalDate.parse(it.date) }.filter { it.year == year }.toSet()
        var best = 0
        var run = 0
        var last: LocalDate? = null
        logged.sorted().forEach { d -> run = if (last?.plusDays(1) == d) run + 1 else 1; best = maxOf(best, run); last = d }
        return Page(
            "days", "No-spend days", "$noSpend ${if (noSpend == 1) "day" else "days"}",
            listOf("of ${counted.size} days", "Longest run of days with an entry: $best"),
        )
    }

    /** "You kept 18% of what you earned"; with nothing earned, the spending only. */
    private fun kept(earned: Long, spent: Long): Page {
        if (earned <= 0) return Page("kept", "Kept", "Spent ${Money.formatList(spent)}", listOf("No income was added this year"))
        val s = Savings(earned, spent)
        val percent = s.rateTenths?.let { (it + if (it < 0) -5 else 5) / 10 } ?: 0
        val line = if (s.savedPaise >= 0) "You kept $percent% of what you earned" else "You spent ${Money.formatList(-s.savedPaise)} more than you earned"
        return Page("kept", "Kept", Money.formatList(s.savedPaise), listOf(line))
    }

    private fun name(m: YearMonth): String = m.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
}
