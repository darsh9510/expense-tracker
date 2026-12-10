package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.ClockStyle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitPlan
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** What happened to an entry, as stored in `transaction_history.action` (docs/DATABASE.md). */
enum class HistoryAction(val label: String) {
    CREATE("Created"),
    EDIT("Edited"),
    DELETE("Moved to Trash"),
    RESTORE("Restored");

    companion object {
        fun from(value: String): HistoryAction = entries.firstOrNull { it.name == value } ?: EDIT
    }
}

/**
 * An entry exactly as it was after a change, including its tags (spec 2.9).
 * [automatic] marks changes the app made by itself, such as a recurring rule.
 */
data class EntrySnapshot(
    val type: String,
    val amountPaise: Long,
    val date: String,
    val time: String?,
    val accountId: String?,
    val toAccountId: String?,
    val categoryId: String?,
    val subcategoryId: String?,
    val note: String?,
    val refundOfId: String?,
    val tags: List<String>,
    val automatic: Boolean = false,
    /** The split, for split bills (spec 3.3). */
    val split: SplitPlan? = null,
) {
    /** The snapshot as a form, so restoring a version goes through the same checks as an edit. */
    fun toForm(): EntryForm = EntryForm(
        type = EntryType.from(type), amountText = EntryForm.amountText(amountPaise), categoryId = categoryId,
        subcategoryId = subcategoryId, accountId = accountId, toAccountId = toAccountId, refundOfId = refundOfId,
        date = date, time = time, note = note.orEmpty(), tags = tags, split = split?.let(SplitForm::from),
    )
}

/** One version in an entry's timeline. */
data class HistoryVersion(val version: Int, val action: HistoryAction, val at: Long, val snapshot: EntrySnapshot)

/** Turns two versions into readable lines such as "Amount ₹250 → ₹280" (spec 2.9). */
object History {

    /**
     * What changed from [before] to [after]. [name] turns an account or category id into its name.
     * The first version has nothing before it, so it lists nothing.
     */
    fun changes(before: EntrySnapshot?, after: EntrySnapshot, name: (String?) -> String): List<String> {
        if (before == null) return emptyList()
        val lines = mutableListOf<String>()
        fun line(label: String, old: String, new: String) { if (old != new) lines += "$label $old → $new" }
        line("Type", typeLabel(before.type), typeLabel(after.type))
        line("Amount", Money.formatList(before.amountPaise), Money.formatList(after.amountPaise))
        line("Date", day(before.date), day(after.date))
        line("Time", time(before.time), time(after.time))
        line(if (after.type == "TRANSFER") "From" else "Account", name(before.accountId), name(after.accountId))
        line("To", name(before.toAccountId), name(after.toAccountId))
        line("Category", name(before.categoryId), name(after.categoryId))
        line("Subcategory", name(before.subcategoryId), name(after.subcategoryId))
        if (before.note.orEmpty() != after.note.orEmpty()) {
            lines += when {
                before.note.isNullOrEmpty() -> "Note added: \"${after.note}\""
                after.note.isNullOrEmpty() -> "Note removed"
                else -> "Note \"${before.note}\" → \"${after.note}\""
            }
        }
        val oldTags = before.tags.sortedBy { it.lowercase() }
        val newTags = after.tags.sortedBy { it.lowercase() }
        if (oldTags != newTags) lines += "Tags ${tagList(oldTags)} → ${tagList(newTags)}"
        if (before.split != after.split) {
            lines += when {
                before.split == null -> "Split with others"
                after.split == null -> "No longer split"
                else -> "Split changed"
            }
        }
        return lines
    }

    /** Pairs each version with the one before it, newest first, for the timeline. */
    fun timeline(versions: List<HistoryVersion>, name: (String?) -> String): List<Pair<HistoryVersion, List<String>>> {
        val ordered = versions.sortedBy { it.version }
        return ordered.mapIndexed { i, v -> v to changes(ordered.getOrNull(i - 1)?.snapshot, v.snapshot, name) }.reversed()
    }

    private fun typeLabel(type: String) = EntryType.from(type).label
    private fun day(date: String) = LocalDate.parse(date).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
    private fun time(t: String?) = t?.let { ClockStyle.time(LocalTime.parse(it)) } ?: "none"
    private fun tagList(tags: List<String>) = if (tags.isEmpty()) "none" else tags.joinToString(", ")
}
