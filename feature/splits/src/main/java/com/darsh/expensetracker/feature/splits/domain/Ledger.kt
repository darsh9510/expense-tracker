package com.darsh.expensetracker.feature.splits.domain

/** Where a ledger line came from (docs/DATABASE.md, `ledger_entries.kind`). */
enum class LedgerKind { SPLIT, LOAN, SETTLEMENT }

/**
 * One "who owes whom" line between you and one person (spec 3.2).
 * Positive: they owe you. Negative: you owe them. Always whole paise.
 */
data class LedgerLine(
    val personId: String,
    val amountPaise: Long,
    val kind: LedgerKind,
    val date: String,
    val note: String? = null,
    val eventId: String? = null,
)

/** A line already saved, with its row id. */
data class SavedLine(val id: String, val line: LedgerLine)

/** What to do to the saved lines of one entry so they match the wanted ones. */
data class LedgerChange(
    val update: List<SavedLine>,
    val insert: List<LedgerLine>,
    val remove: List<String>,
)

object Ledger {

    /**
     * Plans how to replace an entry's lines with [wanted] (spec 3.2: editing replaces the lines,
     * never adds to them). A person's existing line is reused, so each person keeps one row;
     * lines for people no longer in the entry are removed; lines of zero are dropped.
     */
    fun plan(saved: List<SavedLine>, wanted: List<LedgerLine>): LedgerChange {
        val merged = wanted.groupBy { it.personId to it.kind }
            .map { (_, same) -> same.first().copy(amountPaise = same.sumOf { it.amountPaise }) }
            .filter { it.amountPaise != 0L }
        val pool = saved.toMutableList()
        val update = mutableListOf<SavedLine>()
        val insert = mutableListOf<LedgerLine>()
        merged.forEach { line ->
            val match = pool.firstOrNull { it.line.personId == line.personId && it.line.kind == line.kind }
            if (match == null) {
                insert += line
            } else {
                pool -= match
                if (match.line != line) update += SavedLine(match.id, line)
            }
        }
        return LedgerChange(update, insert, pool.map { it.id })
    }

    /** A person's balance: the sum of their live lines. */
    fun balance(lines: List<LedgerLine>): Long = lines.sumOf { it.amountPaise }
}
