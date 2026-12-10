package com.darsh.expensetracker.feature.transactions.domain

/** A new entry filled in from somewhere else, such as a subscription renewal you add by hand (spec 4.4). */
data class EntryPrefill(
    val type: EntryType,
    val amountPaise: Long,
    val accountId: String?,
    val categoryId: String?,
    val subcategoryId: String?,
    val note: String,
    val date: String,
    /** Add a bill from an event (D-34): starts as a split bill in that event. */
    val eventId: String? = null,
)
