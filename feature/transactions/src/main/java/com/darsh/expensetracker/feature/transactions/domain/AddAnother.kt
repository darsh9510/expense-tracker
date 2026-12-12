package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money

/** Save and add another (spec 12.8): what stays on the form for the next entry, and the line saying it worked. */
object AddAnother {
    /** The next form: the same type, date and account(s); amount, category, note, tags and split cleared. */
    fun next(saved: EntryForm, time: String?): EntryForm = EntryForm(
        type = saved.type,
        date = saved.date,
        time = time,
        accountId = saved.accountId,
        toAccountId = saved.toAccountId.takeIf { saved.type == EntryType.TRANSFER },
    )

    /** What the saved entry is called on the line: its subcategory or category, or "Transfer". */
    fun name(saved: EntryForm, categoryNames: Map<String, String>): String =
        saved.subcategoryId?.let(categoryNames::get)
            ?: saved.categoryId?.let(categoryNames::get)
            ?: saved.type.label

    /** "Saved Lunch ₹220 · 3 added". */
    fun line(name: String, paise: Long, count: Int): String =
        "Saved $name ${Money.formatDetail(paise).removeSuffix(".00")} · $count added"
}
