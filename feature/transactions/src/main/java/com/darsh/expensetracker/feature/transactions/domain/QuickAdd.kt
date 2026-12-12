package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money

/** The quick add card's rules (spec 9.1). Plain rules, so they can be tested without a screen. */
object QuickAdd {
    /** How many categories the card shows before "More". */
    const val CHIPS = 8

    /** Only these two can be added quickly; transfers and refunds use More details. */
    val types = listOf(EntryType.EXPENSE, EntryType.INCOME)

    /** Your most used categories of the right kind from the last 90 days, then the usual order. Archived ones are skipped. */
    fun topCategories(all: List<CategoryItem>, uses: Map<String, Int>, type: EntryType): List<CategoryGroup> {
        val kind = type.categoryKind ?: return emptyList()
        return EntryLayout.byUse(CategoryRules.tree(all, kind, forPicker = true), uses) { it.category.id }
    }

    /** The card as it opens: today, your default account, nothing typed. */
    fun blank(type: EntryType, accountId: String?, today: String): EntryForm =
        EntryForm(type = if (type in types) type else EntryType.EXPENSE, accountId = accountId, date = today)

    /** Save needs only an amount above ₹0 and a category. */
    fun canSave(form: EntryForm): Boolean = (com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText) ?: 0L) > 0 && form.categoryId != null

    /** Closing asks "Discard this entry?" only once an amount is typed. */
    fun asksToDiscard(form: EntryForm): Boolean = form.amountText.isNotBlank()

    /** "More details" opens the full entry screen with everything typed so far. */
    fun prefillOf(form: EntryForm): EntryPrefill = EntryPrefill(
        type = form.type,
        amountPaise = com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText)?.coerceAtLeast(0) ?: 0,
        accountId = form.accountId,
        categoryId = form.categoryId,
        subcategoryId = form.subcategoryId,
        note = form.note,
        date = form.date,
    )

    /** The line shown for a moment after saving, such as "Added ₹250 to Food". */
    fun savedText(paise: Long, categoryName: String?): String =
        "Added ${Money.formatList(paise)}" + (categoryName?.let { " to $it" } ?: "")
}
