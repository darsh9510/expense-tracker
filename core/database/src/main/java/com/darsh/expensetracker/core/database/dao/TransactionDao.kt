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
}
