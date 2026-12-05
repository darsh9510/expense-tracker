package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.SplitEntity
import com.darsh.expensetracker.core.database.entity.SplitShareEntity

/** Split bills and each person's part (spec 3.3). */
@Dao
interface SplitDao {
    @Query("SELECT * FROM splits WHERE transaction_id = :transactionId AND is_deleted = 0 LIMIT 1")
    suspend fun forEntry(transactionId: String): SplitEntity?

    /** A split's parts in the order they were typed (you first, then the people as picked). */
    @Query("SELECT * FROM split_shares WHERE split_id = :splitId AND is_deleted = 0 ORDER BY created_at, rowid")
    suspend fun sharesOf(splitId: String): List<SplitShareEntity>

    @Upsert
    suspend fun upsert(split: SplitEntity)

    @Upsert
    suspend fun upsertShares(shares: List<SplitShareEntity>)

    @Query("UPDATE split_shares SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING' WHERE split_id = :splitId AND is_deleted = 0")
    suspend fun removeShares(splitId: String, now: Long)

    @Query("UPDATE splits SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING' WHERE id = :splitId")
    suspend fun remove(splitId: String, now: Long)
}
