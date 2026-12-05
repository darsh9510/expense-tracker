package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.darsh.expensetracker.core.database.entity.SyncTombstoneEntity
import com.darsh.expensetracker.core.database.entity.TransactionHistoryEntity
import kotlinx.coroutines.flow.Flow

/** Edit history (`transaction_history`) and permanent-delete records (`sync_tombstones`), specs 2.9 and 2.11. */
@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(row: TransactionHistoryEntity)

    @Query("SELECT COALESCE(MAX(version), 0) FROM transaction_history WHERE transaction_id = :transactionId")
    suspend fun lastVersion(transactionId: String): Int

    @Query("SELECT * FROM transaction_history WHERE transaction_id = :transactionId AND is_deleted = 0 ORDER BY version")
    fun observe(transactionId: String): Flow<List<TransactionHistoryEntity>>

    @Query("SELECT * FROM transaction_history WHERE transaction_id = :transactionId AND version = :version")
    suspend fun get(transactionId: String, version: Int): TransactionHistoryEntity?

    /** Remembers a row removed for good, so a later sync doesn't bring it back. */
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertTombstone(row: SyncTombstoneEntity)

    @Query("SELECT * FROM sync_tombstones WHERE table_name = :table AND row_id = :rowId")
    suspend fun tombstone(table: String, rowId: String): SyncTombstoneEntity?
}
