package com.darsh.expensetracker.feature.transactions.domain

/**
 * Add again (spec 12.7): a new entry filled in the same way as one you already have, dated now.
 * Nothing links it to the original, or to the rule, subscription, SIP or salary that made the original.
 */
object AddAgain {
    /** Refunds belong to one expense, and loans and settle ups have their own screens, so they can't be added again. */
    fun allowed(type: EntryType, inTrash: Boolean): Boolean = !inTrash && type != EntryType.REFUND

    /**
     * The new form. An archived account or category is left empty, so you pick a current one. The split keeps the
     * same people and method, and stays in its event only while that event is active.
     */
    fun form(
        original: EntryForm,
        date: String,
        time: String?,
        liveAccountIds: Set<String>,
        liveCategoryIds: Set<String>,
        activeEventIds: Set<String>,
    ): EntryForm {
        val categoryOk = original.categoryId != null && original.categoryId in liveCategoryIds
        return original.copy(
            categoryId = original.categoryId.takeIf { categoryOk },
            subcategoryId = original.subcategoryId.takeIf { categoryOk && it != null && it in liveCategoryIds },
            accountId = original.accountId?.takeIf { it in liveAccountIds },
            toAccountId = original.toAccountId?.takeIf { it in liveAccountIds },
            refundOfId = null,
            // A new transfer starts unmarked (spec 21.2).
            tags = if (original.type == EntryType.TRANSFER) emptyList() else original.tags,
            date = date,
            time = time,
            split = original.split?.let { s -> s.copy(eventId = s.eventId?.takeIf { it in activeEventIds }) },
        )
    }
}
