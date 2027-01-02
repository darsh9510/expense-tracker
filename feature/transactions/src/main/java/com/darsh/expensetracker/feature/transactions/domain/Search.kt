package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** What the person typed and picked on the search screen (spec 2.12). Empty text means "no text". */
data class SearchForm(
    val text: String = "",
    val minText: String = "",
    val maxText: String = "",
    val fromDate: LocalDate? = null,
    val toDate: LocalDate? = null,
    val type: EntryType? = null,
    /** Accounts to keep (spec 21.4). Empty means every account. */
    val accountIds: Set<String> = emptySet(),
) {
    val hasFilters: Boolean
        get() = minText.isNotBlank() || maxText.isNotBlank() || fromDate != null || toDate != null || type != null || accountIds.isNotEmpty()
    val isEmpty: Boolean get() = text.isBlank() && !hasFilters

    /** The same words with every filter off. */
    fun withoutFilters() = SearchForm(text = text)
}

/** A search ready for the database. Null fields are ignored. */
data class SearchRequest(
    val hasText: Boolean,
    val ftsQuery: String,
    val like: String,
    val textAmount: Long?,
    val minPaise: Long?,
    val maxPaise: Long?,
    val fromDate: String?,
    val toDate: String?,
    val type: String?,
    val accountIds: List<String> = emptyList(),
)

/** One month of results, newest month first. */
data class MonthResults(val month: YearMonth, val spentPaise: Long, val receivedPaise: Long, val entries: List<EntryRow>)

/** Everything found, with its totals. */
data class SearchResults(val months: List<MonthResults>, val spentPaise: Long, val receivedPaise: Long, val count: Int)

object Search {
    /** The most entries one search shows. Totals cover only what is shown, so the screen says when this is hit. */
    const val LIMIT = 2_000

    /** A full text query that finds nothing useful, for when no words were typed (the query must still be valid). */
    private const val NO_WORDS = "zzqqxxnowords"

    /** The words of [text], lower case, letters and digits only. "D-Mart, groc" gives ["d", "mart", "groc"]. */
    fun words(text: String): List<String> =
        text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

    /** Full text query: every word must start a word in the note, in any order. "dmart groc" gives "dmart* groc*". */
    fun ftsQuery(text: String): String = words(text).joinToString(" ") { "$it*" }.ifEmpty { NO_WORDS }

    /** A LIKE pattern for "contains this text", with % _ and \ taken literally. */
    fun likePattern(text: String): String {
        val escaped = text.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return "%$escaped%"
    }

    /** "500" or "₹1,250.50" typed in the text box also finds entries of exactly that amount. */
    fun amountOf(text: String): Long? = text.trim().takeIf { t -> t.any { it.isDigit() } }?.let { Money.parse(it) }

    /** Problems with the filters, shown under them. Null when they're fine. */
    fun filterError(form: SearchForm): String? {
        val min = form.minText.takeIf { it.isNotBlank() }
        val max = form.maxText.takeIf { it.isNotBlank() }
        if (min != null && Money.parse(min) == null) return "Enter a valid amount in From."
        if (max != null && Money.parse(max) == null) return "Enter a valid amount in To."
        if (min != null && max != null && Money.parse(min)!! > Money.parse(max)!!) return "The From amount is more than To."
        if (form.fromDate != null && form.toDate != null && form.fromDate > form.toDate) return "The From date is after To."
        return null
    }

    /** The database search for a form, or null when there is nothing to search or a filter is wrong. */
    fun request(form: SearchForm): SearchRequest? {
        if (form.isEmpty || filterError(form) != null) return null
        val text = form.text.trim()
        return SearchRequest(
            hasText = text.isNotEmpty(),
            ftsQuery = ftsQuery(text),
            like = likePattern(text),
            textAmount = amountOf(text),
            minPaise = form.minText.takeIf { it.isNotBlank() }?.let(Money::parse),
            maxPaise = form.maxText.takeIf { it.isNotBlank() }?.let(Money::parse),
            fromDate = form.fromDate?.toString(),
            toDate = form.toDate?.toString(),
            type = form.type?.name,
            accountIds = form.accountIds.sorted(),
        )
    }

    /** The filters in a few words for the folded list, such as "Transfer · HDFC Savings" (spec 21.4). Empty when none are on. */
    fun filterWords(form: SearchForm, accountNames: Map<String, String>): String {
        fun range(from: String?, to: String?): String? = when {
            from != null && to != null -> "$from to $to"
            from != null -> "From $from"
            to != null -> "Up to $to"
            else -> null
        }
        fun amount(text: String) = text.takeIf { it.isNotBlank() }?.let { t -> Money.parse(t)?.let(Money::formatList) ?: t }
        return listOfNotNull(
            form.type?.label,
            form.accountIds.mapNotNull(accountNames::get).sorted().joinToString(", ").ifEmpty { null },
            range(amount(form.minText), amount(form.maxText)),
            range(form.fromDate?.format(DAY), form.toDate?.format(DAY)),
        ).joinToString(" · ")
    }

    private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")

    /** What an entry adds to "received": income and refunds. Transfers count as neither. */
    fun receivedBy(e: EntryRow): Long = if (e.type == "INCOME" || e.type == "REFUND") e.mySharePaise else 0

    /** Groups results (already newest first) by month, with totals per month and overall. */
    fun results(entries: List<EntryRow>): SearchResults {
        val months = entries.groupBy { com.darsh.expensetracker.core.common.PayMonth.of(LocalDate.parse(it.date)) }.map { (month, rows) ->
            MonthResults(month, rows.sumOf(EntryList::spentBy), rows.sumOf(::receivedBy), rows)
        }
        return SearchResults(months, months.sumOf { it.spentPaise }, months.sumOf { it.receivedPaise }, entries.size)
    }
}
