package com.darsh.expensetracker.feature.splits.domain

/**
 * Moves entries to Trash, the same way as deleting them on the entry screen. The entries code lives in
 * feature:transactions, which provides this, so deleting an event (D-45) can take its entries with it.
 */
fun interface EntryTrash {
    suspend fun moveToTrash(ids: List<String>)
}
