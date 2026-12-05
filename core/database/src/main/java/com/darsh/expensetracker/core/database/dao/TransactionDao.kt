package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.TransactionEntity

/** Reads and writes the `transactions` table. Grows with each v0.2 feature. */
@Dao
interface TransactionDao {
    @Upsert
    suspend fun upsert(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: String): TransactionEntity?

    /**
     * Removes an entry for good. Only used to undo saving a brand-new entry straight away,
     * before it was ever shown anywhere else. Everything else goes to Trash instead.
     */
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteForGood(id: String)

    @Query("DELETE FROM transaction_tags WHERE transaction_id = :transactionId")
    suspend fun deleteTagLinksForGood(transactionId: String)
}
