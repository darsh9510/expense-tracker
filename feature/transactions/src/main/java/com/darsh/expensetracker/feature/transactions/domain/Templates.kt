package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitPlan

/**
 * An entry kept for reuse, without a date: what a template fills in (spec 2.8) and what a
 * recurring rule creates (spec 2.7). [amountPaise] null means "type the amount each time".
 */
data class EntryDraft(
    val type: EntryType,
    val amountPaise: Long?,
    val categoryId: String?,
    val subcategoryId: String?,
    val accountId: String?,
    val toAccountId: String?,
    val note: String?,
    val tags: List<String>,
    /** The split's people and method, for split bills (spec 3.3). */
    val split: SplitPlan? = null,
)

/** A saved template such as "Metro ₹40". */
data class TemplateItem(val id: String, val name: String, val draft: EntryDraft, val useCount: Int, val sortOrder: Int)

/** The template rules (spec 2.8). */
object Templates {

    /** What a form becomes as a template. A blank or zero amount is left out, so it's typed each time. */
    fun draftOf(form: EntryForm): EntryDraft = EntryDraft(
        type = form.type,
        amountPaise = com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText)?.takeIf { it > 0 },
        categoryId = form.categoryId,
        subcategoryId = form.subcategoryId,
        accountId = form.accountId,
        toAccountId = if (form.type == EntryType.TRANSFER) form.toAccountId else null,
        note = form.note.trim().ifEmpty { null },
        // A template or recurring transfer starts unmarked (spec 21.2).
        tags = if (form.type == EntryType.TRANSFER) emptyList() else EntryForm.cleanTags(form.tags),
        split = form.split?.takeIf { form.type == EntryType.EXPENSE }?.toPlan(com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText) ?: 0),
    )

    /** Most used first; ties keep the order they were made in. */
    fun ordered(templates: List<TemplateItem>): List<TemplateItem> =
        templates.sortedWith(compareByDescending<TemplateItem> { it.useCount }.thenBy { it.sortOrder }.thenBy { it.name.lowercase() })

    /**
     * A suggested name: the note, else the subcategory, else the category, else the type,
     * followed by the amount when there is one. For example "Metro and bus ₹40".
     */
    fun suggestedName(draft: EntryDraft, categoryName: String?, subcategoryName: String?): String {
        val what = draft.note ?: subcategoryName ?: categoryName ?: draft.type.label
        return draft.amountPaise?.let { "$what ${Money.formatList(it)}" } ?: what
    }

    fun nameError(name: String, otherNames: List<String>): String? {
        val clean = name.trim()
        return when {
            clean.isEmpty() -> "Give the template a name."
            clean.length > 40 -> "Keep the name under 40 letters."
            otherNames.any { it.trim().equals(clean, ignoreCase = true) } -> "You already have a template called \"$clean\"."
            else -> null
        }
    }

    /**
     * The entry form a draft fills in on [date]. An account or category that is archived or gone
     * (not in [liveAccountIds] / [liveCategoryIds]) is left empty to pick again.
     */
    fun fill(draft: EntryDraft, date: String, time: String?, liveAccountIds: Set<String>, liveCategoryIds: Set<String>): EntryForm {
        val categoryOk = draft.categoryId != null && draft.categoryId in liveCategoryIds
        return EntryForm(
            type = draft.type,
            amountText = draft.amountPaise?.let(EntryForm::amountText).orEmpty(),
            categoryId = draft.categoryId.takeIf { categoryOk },
            subcategoryId = draft.subcategoryId.takeIf { categoryOk && it != null && it in liveCategoryIds },
            accountId = draft.accountId?.takeIf { it in liveAccountIds },
            toAccountId = draft.toAccountId?.takeIf { it in liveAccountIds },
            date = date,
            time = time,
            note = draft.note.orEmpty(),
            tags = draft.tags,
            split = draft.split?.takeIf { draft.type == EntryType.EXPENSE }?.let(SplitForm::from),
        )
    }
}
