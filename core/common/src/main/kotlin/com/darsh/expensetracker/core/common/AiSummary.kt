package com.darsh.expensetracker.core.common

import java.time.LocalDate

/**
 * The summary the AI sees (spec 8.2): tables of totals, never notes, descriptions or single entries.
 * Each feature adds its own tables through [AiSummarySource], with its own money rules, the same way it feeds
 * the Plan tab's upcoming list. Pure Kotlin, so every rule here is tested without a phone.
 */

/** What a column holds. Money is paise, shown as ₹ with Indian grouping. */
enum class AiColumnKind { MONEY, COUNT, PERCENT }

data class AiColumn(val name: String, val kind: AiColumnKind = AiColumnKind.MONEY)

/** One line of a table: a label (a category, an account, a month…) and one number per column (null = blank). */
data class AiRow(val label: String, val values: List<Long?>)

/**
 * A table of totals. [total] is worked out by the feature, from paise, so the AI never adds up itself.
 * [canMerge] tables may have their smallest lines merged into "Other" to keep the summary under its size cap;
 * rows must then be biggest first, and every column must add up (money or count).
 */
data class AiTable(
    val title: String,
    val columns: List<AiColumn>,
    val rows: List<AiRow>,
    val total: AiRow? = null,
    val note: String? = null,
    val canMerge: Boolean = false,
)

/** What a summary is for: a report on one period, or chat over the last 12 months and this one. */
enum class AiSummaryKind { REPORT, CHAT }

/**
 * The period a summary covers. For [AiSummaryKind.REPORT], [start] to [end] with [previousStart] to [previousEnd]
 * to compare with. For [AiSummaryKind.CHAT], [months] lists each month, oldest first.
 */
data class AiScope(
    val kind: AiSummaryKind,
    val start: LocalDate,
    val end: LocalDate,
    val previousStart: LocalDate,
    val previousEnd: LocalDate,
    val today: LocalDate,
    val label: String,
    val previousLabel: String,
) {
    /** The first day of each month the scope touches, oldest first. */
    val months: List<LocalDate>
        get() = generateSequence(start.withDayOfMonth(1)) { it.plusMonths(1) }.takeWhile { !it.isAfter(end) }.toList()

    companion object {
        /** Chat: the last 12 complete months and this month so far. */
        fun chat(today: LocalDate): AiScope {
            val start = today.withDayOfMonth(1).minusMonths(12)
            val prevStart = start.minusMonths(13)
            return AiScope(AiSummaryKind.CHAT, start, today, prevStart, start.minusDays(1), today,
                "the last 12 months and this month so far", "the 13 months before")
        }
    }
}

/** A feature that adds tables to the AI summary. */
interface AiSummarySource {
    /** Where its tables go, smaller first. */
    val order: Int
    suspend fun tables(scope: AiScope): List<AiTable>
}

/** Turns tables into the text sent to the AI, and keeps it under the size cap. */
object AiSummaryText {
    /** About 6,000 words: fits Groq's free per-minute limit with room for the instructions (spec 8.2). */
    const val MAX_CHARS = 24_000
    const val OTHER = "Other"

    fun render(scope: AiScope, tables: List<AiTable>): String = buildString {
        append("Money summary for ").append(scope.label).append(" (")
        append(rangeText(scope.start, scope.end)).append(").\n")
        if (scope.kind == AiSummaryKind.REPORT) {
            append("Compared with ").append(scope.previousLabel).append(" (").append(rangeText(scope.previousStart, scope.previousEnd)).append(").\n")
        }
        append("Today is ").append(scope.today).append(". Amounts are Indian rupees. Every table's TOTAL line is already worked out.\n")
        for (t in tables) {
            append('\n').append("## ").append(t.title).append('\n')
            t.note?.let { append(it).append('\n') }
            append("| ").append((listOf("") + t.columns.map { it.name }).joinToString(" | ").trimStart()).append(" |\n")
            for (r in t.rows) append(line(t, r))
            t.total?.let { append(line(t, it.copy(label = "TOTAL"))) }
        }
    }.trimEnd() + "\n"

    /**
     * The summary text, cut down to fit [maxChars]: in the mergeable table with the most lines, the smallest lines
     * become one "Other" line (with their sums), until it fits or nothing more can be merged. Totals don't change.
     */
    fun fit(scope: AiScope, tables: List<AiTable>, maxChars: Int = MAX_CHARS): String {
        var current = tables
        var text = render(scope, current)
        while (text.length > maxChars) {
            val idx = current.indices.filter { current[it].canMerge && current[it].rows.size > 2 }
                .maxByOrNull { current[it].rows.size } ?: break
            val t = current[idx]
            val keep = maxOf(1, t.rows.size - maxOf(2, t.rows.size / 4))
            current = current.toMutableList().also { it[idx] = merge(t, keep) }
            text = render(scope, current)
        }
        return text
    }

    /** Keeps the first [keep] lines and puts the rest into one "Other" line. */
    fun merge(table: AiTable, keep: Int): AiTable {
        val already = table.rows.lastOrNull()?.takeIf { it.label.startsWith(OTHER) }
        val body = if (already != null) table.rows.dropLast(1) else table.rows
        if (body.size <= keep) return table
        val rest = body.drop(keep) + listOfNotNull(already)
        val sums = table.columns.indices.map { i -> rest.mapNotNull { it.values.getOrNull(i) }.takeIf { it.isNotEmpty() }?.sum() }
        return table.copy(rows = body.take(keep) + AiRow(OTHER, sums))
    }

    private fun line(t: AiTable, r: AiRow): String =
        "| " + (listOf(r.label) + t.columns.mapIndexed { i, c -> cell(r.values.getOrNull(i), c.kind) }).joinToString(" | ") + " |\n"

    fun cell(value: Long?, kind: AiColumnKind): String = when {
        value == null -> ""
        kind == AiColumnKind.MONEY -> money(value)
        kind == AiColumnKind.PERCENT -> "$value%"
        else -> value.toString()
    }

    /** ₹1,23,456.50 or ₹500, with a plain minus so the AI reads it as negative. */
    fun money(paise: Long): String = (if (paise < 0) "-" else "") + Money.formatList(Math.abs(paise))

    fun rangeText(start: LocalDate, end: LocalDate): String = "$start to $end"
}

/**
 * Hides people's names (spec 8.2): each person becomes "Person 1", "Person 2"… in what is sent, and back again in
 * what comes back. Names are matched as whole words, ignoring case, longest first (so "Raj Kumar" before "Raj").
 */
class PeopleAliases(names: List<String>) {
    private val byName: List<Pair<String, String>>
    private val byLabel: List<Pair<String, String>>

    init {
        val unique = names.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        val labelled = unique.mapIndexed { i, n -> n to "Person ${i + 1}" }
        byName = labelled.sortedByDescending { it.first.length }
        byLabel = labelled.sortedByDescending { it.second.length }
    }

    /** Replaces every person's name with their label. */
    fun hide(text: String): String = byName.fold(text) { acc, (name, label) -> wordRegex(name).replace(acc, label) }

    /** Puts the names back where the answer uses a label. */
    fun show(text: String): String = byLabel.fold(text) { acc, (name, label) ->
        Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(label) + "(?![\\p{N}])").replace(acc) { name }
    }

    private fun wordRegex(name: String) =
        Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(name) + "(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
}
