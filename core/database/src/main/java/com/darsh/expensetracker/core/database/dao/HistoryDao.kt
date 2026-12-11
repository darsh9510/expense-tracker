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

    /**
     * An entry was deleted for good: its history is marked deleted from [now], and removed 90 days later
     * by the clean up (specs 2.9, 9.4). The mark syncs, so every phone counts from the same day.
     */
    @Query(
        """
        UPDATE transaction_history SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING'
        WHERE transaction_id = :transactionId AND is_deleted = 0
        """,
    )
    suspend fun markGone(transactionId: String, now: Long)

    /** History of entries deleted for good before the mark existed starts its 90 days now (spec 9.4). */
    @Query(
        """
        UPDATE transaction_history SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING'
        WHERE is_deleted = 0 AND transaction_id NOT IN (SELECT id FROM transactions)
        """,
    )
    suspend fun markOrphans(now: Long)

    /** History rows of entries deleted for good, marked before [cutoff]. */
    @Query(
        """
        SELECT id FROM transaction_history
        WHERE is_deleted = 1 AND deleted_at < :cutoff AND transaction_id NOT IN (SELECT id FROM transactions)
        """,
    )
    suspend fun goneBefore(cutoff: Long): List<String>

    @Query("DELETE FROM transaction_history WHERE id IN (:ids)")
    suspend fun deleteForGood(ids: List<String>)

    /** Remembers a row removed for good, so a later sync doesn't bring it back. */
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertTombstone(row: SyncTombstoneEntity)

    @Query("SELECT * FROM sync_tombstones WHERE table_name = :table AND row_id = :rowId")
    suspend fun tombstone(table: String, rowId: String): SyncTombstoneEntity?
}
