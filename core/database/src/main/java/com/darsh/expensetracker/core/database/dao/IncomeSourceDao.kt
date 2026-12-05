package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.IncomeSourceEntity
import kotlinx.coroutines.flow.Flow

/** An income entry in one of the given categories (specs 4.7 and 4.8). */
data class IncomeEntryRow(val date: String, val amountPaise: Long, val categoryId: String?)

/** Reads and writes `income_sources` (docs/DATABASE.md section 6). */
@Dao
interface IncomeSourceDao {
    @Query("SELECT * FROM income_sources WHERE is_deleted = 0 ORDER BY created_at")
    fun observeAll(): Flow<List<IncomeSourceEntity>>

    @Query("SELECT * FROM income_sources WHERE is_deleted = 0 ORDER BY created_at")
    suspend fun all(): List<IncomeSourceEntity>

    @Upsert
    suspend fun upsert(source: IncomeSourceEntity)

    /** Income entries in these categories that aren't in Trash. */
    @Query(
        """
        SELECT date, amount_paise AS amountPaise, category_id AS categoryId FROM transactions
        WHERE is_deleted = 0 AND type = 'INCOME' AND category_id IN (:categoryIds)
        """,
    )
    fun observeEntries(categoryIds: List<String>): Flow<List<IncomeEntryRow>>

    /** How many income entries in [categoryId] fall in the month starting with [monthPrefix] ("2026-12"). */
    @Query(
        """
        SELECT COUNT(*) FROM transactions
        WHERE is_deleted = 0 AND type = 'INCOME' AND category_id = :categoryId AND date LIKE :monthPrefix || '%'
        """,
    )
    suspend fun countInMonth(categoryId: String, monthPrefix: String): Int
}
