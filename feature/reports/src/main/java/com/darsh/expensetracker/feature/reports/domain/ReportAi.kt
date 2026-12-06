package com.darsh.expensetracker.feature.reports.domain

import com.darsh.expensetracker.core.common.AiColumn
import com.darsh.expensetracker.core.common.AiColumnKind
import com.darsh.expensetracker.core.common.AiRow
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiTable
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * The Reports tab's numbers as tables for the AI summary (spec 8.2). Same money rules as Reports (D-20): your
 * share only, refunds lower their expense, transfers and debts never count. Only names and totals go in: never
 * notes or single entries. Pure, so tested without a phone.
 */
object ReportAi {
    /** Names for ids: categories (with deleted ones), accounts and tags. */
    data class Names(val categories: Map<String, CategoryInfo>, val accounts: Map<String, String>, val tags: Map<String, String>) {
        fun category(id: String?) = id?.let { categories[it]?.name } ?: "No category"
        fun account(id: String?) = id?.let { accounts[it] } ?: "Unknown account"
        fun tag(id: String) = tags[id] ?: "Unknown tag"
    }

    private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
    private const val TOTAL = "Total"

    /** The first table of a review and of chat. Without it, there was no money in the period. */
    const val TOTALS = "Totals"
    const val EACH_MONTH = "Each month"

    /** What an entry adds to spending: your share of an expense, less a refund linked to one. */
    fun spending(e: ReportEntry): Long = when {
        e.type == ReportEntry.TYPE_EXPENSE -> e.mySharePaise
        e.isLinkedRefund -> -e.mySharePaise
        else -> 0L
    }

    /** What an entry adds to income: income and standalone cashback. */
    fun income(e: ReportEntry): Long = if (e.type == ReportEntry.TYPE_INCOME || e.isCashback) e.mySharePaise else 0L

    private fun between(entries: List<ReportEntry>, start: LocalDate, end: LocalDate) = entries.filter { it.day in start..end }

    /** Tables for a review of one period, compared with the period before (specs 8.3 and 8.4). */
    fun reportTables(scope: AiScope, entries: List<ReportEntry>, names: Names): List<AiTable> {
        val now = between(entries, scope.start, scope.end)
        if (now.isEmpty()) return emptyList()
        val before = between(entries, scope.previousStart, scope.previousEnd)
        val tables = mutableListOf<AiTable>()

        val spent = ReportMath.spent(now)
        val spentBefore = ReportMath.spent(before)
        val earned = ReportMath.income(now)
        val earnedBefore = ReportMath.income(before)
        tables += AiTable(
            TOTALS, listOf(AiColumn("This period"), AiColumn("Period before"), AiColumn("Change")),
            listOf(
                AiRow("Spent", listOf(spent, spentBefore, spent - spentBefore)),
                AiRow("Income", listOf(earned, earnedBefore, earned - earnedBefore)),
                AiRow("Saved (income - spent)", listOf(earned - spent, earnedBefore - spentBefore, (earned - spent) - (earnedBefore - spentBefore))),
            ),
        )

        val cats = Breakdown.lines(now, before, names.categories)
        if (cats.isNotEmpty()) {
            val counts = now.filter { it.type == ReportEntry.TYPE_EXPENSE }.groupingBy { it.categoryId }.eachCount()
            tables += AiTable(
                "Spending by category",
                listOf(AiColumn("Spent"), AiColumn("Entries", AiColumnKind.COUNT), AiColumn("Period before"), AiColumn("Change")),
                cats.map { l -> AiRow(names.category(l.id), listOf(l.paise, (counts[l.id] ?: 0).toLong(), l.paise - l.changePaise, l.changePaise)) },
                total = AiRow("", listOf(cats.sumOf { it.paise }, cats.sumOf { (counts[it.id] ?: 0).toLong() }, cats.sumOf { it.paise - it.changePaise }, cats.sumOf { it.changePaise })),
                canMerge = true,
            )
            val subs = cats.flatMap { c ->
                Breakdown.lines(now, before, names.categories, parentId = c.id)
                    .filter { it.id != null }
                    .map { s -> AiRow(names.category(c.id) + " > " + s.name, listOf(s.paise, s.changePaise)) }
            }.sortedByDescending { it.values[0] }
            if (subs.isNotEmpty()) {
                tables += AiTable(
                    "Spending by subcategory", listOf(AiColumn("Spent"), AiColumn("Change")), subs,
                    note = "Only entries with a subcategory. Each is also inside its category above.",
                    canMerge = true,
                )
            }
        }

        val inc = Breakdown.lines(now, before, names.categories, income = true)
        if (inc.isNotEmpty()) {
            tables += AiTable(
                "Income by category", listOf(AiColumn("Income"), AiColumn("Period before")),
                inc.map { l -> AiRow(names.category(l.id), listOf(l.paise, l.paise - l.changePaise)) },
                total = AiRow("", listOf(inc.sumOf { it.paise }, inc.sumOf { it.paise - it.changePaise })),
                canMerge = true,
            )
        }

        byAccount(now, names)?.let { rows ->
            tables += AiTable("Spending by account", listOf(AiColumn("Spent")), rows.map { AiRow(it.first, listOf(it.second)) },
                total = AiRow("", listOf(rows.sumOf { it.second })), canMerge = true)
        }
        byTag(now, names)?.let { rows ->
            tables += AiTable("Spending by tag", listOf(AiColumn("Spent")), rows.map { AiRow(it.first, listOf(it.second)) },
                note = TAG_NOTE, canMerge = true)
        }
        return tables
    }

    /** Tables for chat: every month of the last 12 and this one (spec 8.5). */
    fun chatTables(scope: AiScope, entries: List<ReportEntry>, names: Names): List<AiTable> {
        if (between(entries, scope.start, scope.end).isEmpty()) return emptyList()
        val months = scope.months.map(YearMonth::from)
        val byMonth = months.associateWith { m -> between(entries, m.atDay(1), minOf(m.atEndOfMonth(), scope.end)) }
        val tables = mutableListOf<AiTable>()

        val monthRows = months.map { m ->
            val list = byMonth.getValue(m)
            val s = ReportMath.spent(list)
            val i = ReportMath.income(list)
            AiRow(m.format(MONTH) + if (m == YearMonth.from(scope.today)) " (so far)" else "", listOf(s, i, i - s))
        }
        tables += AiTable(
            EACH_MONTH, listOf(AiColumn("Spent"), AiColumn("Income"), AiColumn("Saved (income - spent)")), monthRows,
            total = AiRow("", (0..2).map { i -> monthRows.sumOf { it.values[i] ?: 0L } }),
        )

        /** One line per name, one column per month and a total, biggest total first. */
        fun perMonth(title: String, keys: (List<ReportEntry>) -> Map<String, Long>, note: String? = null, showTotal: Boolean = true, monthsShown: List<YearMonth> = months): AiTable? {
            val perM = monthsShown.map { keys(byMonth.getValue(it)) }
            val labels = perM.flatMap { it.keys }.toSet()
            if (labels.isEmpty()) return null
            val rows = labels.map { label ->
                val values = perM.map { it[label] ?: 0L }
                AiRow(label, values + values.sum())
            }.sortedByDescending { it.values.last() }
            val columns = monthsShown.map { AiColumn(it.format(MONTH)) } + AiColumn(TOTAL)
            val total = if (showTotal) AiRow("", columns.indices.map { i -> rows.sumOf { it.values[i] ?: 0L } }) else null
            return AiTable(title, columns, rows, total = total, note = note, canMerge = true)
        }

        perMonth("Spending by category, each month", { list ->
            Breakdown.lines(list, emptyList(), names.categories).associate { names.category(it.id) to it.paise }
        })?.let { tables += it }
        perMonth("Spending by subcategory, last 3 months", { list ->
            Breakdown.lines(list, emptyList(), names.categories).flatMap { c ->
                Breakdown.lines(list, emptyList(), names.categories, parentId = c.id).filter { it.id != null }
                    .map { names.category(c.id) + " > " + it.name to it.paise }
            }.toMap()
        }, note = "Only entries with a subcategory.", monthsShown = months.takeLast(3))?.let { tables += it }
        perMonth("Income by category, each month", { list ->
            Breakdown.lines(list, emptyList(), names.categories, income = true).associate { names.category(it.id) to it.paise }
        })?.let { tables += it }
        perMonth("Spending by account, each month", { list -> byAccount(list, names).orEmpty().toMap() })?.let { tables += it }
        perMonth("Spending by tag, each month", { list -> byTag(list, names).orEmpty().toMap() }, note = TAG_NOTE, showTotal = false)?.let { tables += it }
        return tables
    }

    private const val TAG_NOTE = "An entry with two tags counts under both, so tags have no total."

    /** Spending by the account it was paid from, biggest first. */
    private fun byAccount(list: List<ReportEntry>, names: Names): List<Pair<String, Long>>? =
        list.filter { spending(it) != 0L }.groupBy { names.account(it.accountId) }
            .mapValues { (_, rows) -> rows.sumOf(::spending) }
            .filter { it.value > 0 }.toList().sortedByDescending { it.second }.takeIf { it.isNotEmpty() }

    /** Spending by tag, biggest first. A linked refund carries its expense's tags (spec 5.8). */
    private fun byTag(list: List<ReportEntry>, names: Names): List<Pair<String, Long>>? =
        list.filter { spending(it) != 0L }.flatMap { e -> e.tagIds.map { names.tag(it) to spending(e) } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
            .filter { it.value > 0 }.toList().sortedByDescending { it.second }.takeIf { it.isNotEmpty() }
}
