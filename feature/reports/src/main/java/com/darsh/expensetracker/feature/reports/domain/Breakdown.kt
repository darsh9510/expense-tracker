package com.darsh.expensetracker.feature.reports.domain

import java.time.LocalDate

/** A category's name and look, for reports. */
data class CategoryInfo(val id: String, val name: String, val icon: String, val color: String, val parentId: String?, val isDeleted: Boolean = false)

/** One line of a breakdown: a category (or subcategory) with its amount, share of the total and change. */
data class BreakdownLine(
    /** The category or subcategory id; null is "No subcategory". */
    val id: String?,
    val name: String,
    val icon: String,
    val color: String,
    val paise: Long,
    /** Whole percent of the breakdown's total. */
    val percent: Int,
    /** Change from the period before. */
    val changePaise: Long,
)

/** One bar of a trend chart. [paise] is null before your first entry, so it's left out of the average. */
data class TrendBar(val period: Period, val paise: Long?, val isCurrent: Boolean)

/** A top spend: the expense and what's left after its refunds. */
data class TopSpend(val entry: ReportEntry, val refundedPaise: Long) {
    val netPaise: Long get() = entry.mySharePaise - refundedPaise
}

/** Category breakdown, trends and top spends (specs 5.2, 5.3 and 5.4). Pure, so tested without a phone. */
object Breakdown {
    /** Below this share a category is grouped as Other in the chart (spec 5.2; 5% since spec 10.4 item 3). */
    const val OTHERS_BELOW_PERCENT = 5
    const val OTHERS_COLOR = "#9E9E9E"
    const val NO_SUBCATEGORY = "No subcategory"
    const val OTHER = "Other"

    /**
     * Whole percents for the chart's labels that add up to exactly 100 (spec 10.4 item 3): each is rounded down,
     * then whatever is left from rounding goes to the biggest slice.
     */
    fun labelPercents(paise: List<Long>): List<Int> {
        val total = paise.sum()
        if (total <= 0) return paise.map { 0 }
        val down = paise.map { (it * 100 / total).toInt() }
        val biggest = paise.indices.maxByOrNull { paise[it] } ?: return down
        return down.mapIndexed { i, p -> if (i == biggest) p + (100 - down.sum()) else p }
    }

    /** "Food 32%", with long names cut so labels fit beside the ring. */
    fun sliceLabel(name: String, percent: Int, maxChars: Int = 12): String {
        val short = if (name.length <= maxChars) name else name.take(maxChars - 1).trimEnd() + "…"
        return "$short $percent%"
    }

    /** What an entry adds to spending in its category: expenses add your share, linked refunds take it away. */
    private fun spendingOf(e: ReportEntry): Long = when {
        e.type == ReportEntry.TYPE_EXPENSE -> e.mySharePaise
        e.isLinkedRefund -> -e.mySharePaise
        else -> 0L
    }

    private fun incomeOf(e: ReportEntry): Long = if (e.type == ReportEntry.TYPE_INCOME || e.isCashback) e.mySharePaise else 0L

    /**
     * Spending (or income, with [income]) by top-level category, biggest first. With [parentId], by that
     * category's subcategories instead, with "No subcategory" for entries without one. A category whose refunds
     * outweigh its spending shows ₹0, never a negative amount.
     */
    fun lines(
        now: List<ReportEntry>,
        before: List<ReportEntry>,
        categories: Map<String, CategoryInfo>,
        income: Boolean = false,
        parentId: String? = null,
    ): List<BreakdownLine> {
        val amount: (ReportEntry) -> Long = if (income) ::incomeOf else ::spendingOf
        fun group(list: List<ReportEntry>): Map<String?, Long> =
            list.filter { amount(it) != 0L && (parentId == null || it.categoryId == parentId) }
                .groupBy { if (parentId == null) it.categoryId else it.subcategoryId }
                .mapValues { (_, rows) -> maxOf(0L, rows.sumOf(amount)) }
        val nowBy = group(now)
        val beforeBy = group(before)
        val total = nowBy.values.sum()
        val parent = parentId?.let { categories[it] }
        return nowBy.filter { it.value > 0 }.map { (id, paise) ->
            val info = id?.let { categories[it] }
            BreakdownLine(
                id = id,
                name = info?.name ?: if (parentId != null && id == null) NO_SUBCATEGORY else "Unknown",
                icon = info?.icon ?: parent?.icon ?: "Category",
                color = info?.color ?: parent?.color ?: OTHERS_COLOR,
                paise = paise,
                percent = percentOf(paise, total),
                changePaise = paise - (beforeBy[id] ?: 0L),
            )
        }.sortedWith(compareByDescending<BreakdownLine> { it.paise }.thenBy { it.name })
    }

    /**
     * The chart's slices: lines under [OTHERS_BELOW_PERCENT] go into one grey Other slice at the end
     * (only when there are two or more of them; a single small one keeps its own name).
     */
    fun chartSlices(lines: List<BreakdownLine>): List<BreakdownLine> {
        val total = lines.sumOf { it.paise }
        val (big, small) = lines.partition { it.paise * 100 >= OTHERS_BELOW_PERCENT * total }
        if (small.size < 2) return lines
        val others = small.sumOf { it.paise }
        return big + BreakdownLine(null, OTHER, "Category", OTHERS_COLOR, others, percentOf(others, total), 0L)
    }

    /** Whole percent of [total], rounded half up. */
    fun percentOf(part: Long, total: Long): Int = if (total <= 0) 0 else ((part * 200 + total) / (total * 2)).toInt()

    /**
     * The bars of a trend chart (spec 5.3): the last 6 periods of the kind, ending with [period]. A custom range
     * is split into days (up to 31 days), weeks (up to 26 weeks) or months, cut to the range.
     */
    fun trendPeriods(period: Period): List<Period> = when (period.kind) {
        PeriodKind.CUSTOM -> {
            val step = when {
                period.days <= 31 -> PeriodKind.CUSTOM
                period.days <= 26 * 7 -> PeriodKind.WEEK
                else -> PeriodKind.MONTH
            }
            generateSequence(Period.of(step, period.start)) { it.next().takeIf { n -> !n.start.isAfter(period.end) } }
                .map { Period(it.kind, maxOf(it.start, period.start), minOf(it.end, period.end)) }
                .toList()
        }
        else -> (5 downTo 0).map { back -> (0 until back).fold(period) { p, _ -> p.previous() } }
    }

    /** Spending per bar, all categories or one. Bars that end before [firstEntry] have no amount. */
    fun trend(entries: List<ReportEntry>, bars: List<Period>, firstEntry: LocalDate?, today: LocalDate, categoryId: String? = null): List<TrendBar> {
        val mine = if (categoryId == null) entries else entries.filter { it.categoryId == categoryId }
        return bars.map { p ->
            val known = firstEntry != null && !p.end.isBefore(firstEntry)
            TrendBar(p, if (known) maxOf(0L, ReportMath.spent(ReportMath.inPeriod(mine, p))) else null, p.isCurrent(today))
        }
    }

    /** The average of the bars that have an amount, or null if none do. */
    fun average(bars: List<TrendBar>): Long? {
        val known = bars.mapNotNull { it.paise }
        return if (known.isEmpty()) null else known.sum() / known.size
    }

    /** Expenses by what's left after refunds, biggest first; the newer first when two are equal (spec 5.4). */
    fun topSpends(entries: List<ReportEntry>, limit: Int = Int.MAX_VALUE): List<TopSpend> {
        val refunded = entries.filter { it.isLinkedRefund }.groupBy { it.refundOfId }.mapValues { (_, r) -> r.sumOf { it.mySharePaise } }
        return entries.filter { it.type == ReportEntry.TYPE_EXPENSE }
            .map { TopSpend(it, refunded[it.id] ?: 0L) }
            .sortedWith(compareByDescending<TopSpend> { it.netPaise }.thenByDescending { it.entry.date })
            .take(limit)
    }
}
