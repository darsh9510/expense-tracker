package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.BudgetAlertEntity
import com.darsh.expensetracker.core.database.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

/** An alert already sent: which budget row, which month and which level (80 or 100). */
data class SentAlertRow(val budgetId: String, val month: String, val level: Int)

/** Reads and writes the Plan tab's tables (docs/DATABASE.md section 8). */
@Dao
interface PlanningDao {
    // ----- Budgets (spec 6.1) -----

    /** Every budget row not in Trash. A category can have several, one per month its limit changed. */
    @Query("SELECT * FROM budgets WHERE is_deleted = 0 ORDER BY effective_from")
    fun observeBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE is_deleted = 0 ORDER BY effective_from")
    suspend fun budgets(): List<BudgetEntity>

    @Upsert
    suspend fun upsertBudget(budget: BudgetEntity)

    /** Moves every row of one budget to Trash. [categoryId] null is the overall budget. */
    @Query(
        """
        UPDATE budgets SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING'
        WHERE is_deleted = 0 AND ((:categoryId IS NULL AND category_id IS NULL) OR category_id = :categoryId)
        """,
    )
    suspend fun deleteBudget(categoryId: String?, now: Long)

    /** Budgets of categories in Trash go to Trash too (spec 6.1). */
    @Query(
        """
        UPDATE budgets SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING'
        WHERE is_deleted = 0 AND category_id IN (SELECT id FROM categories WHERE is_deleted = 1)
        """,
    )
    suspend fun deleteBudgetsOfDeletedCategories(now: Long)

    @Query("SELECT budget_id AS budgetId, month, level FROM budget_alerts WHERE month = :month AND is_deleted = 0")
    suspend fun alertsIn(month: String): List<SentAlertRow>

    /** Returns -1 when that alert was already saved (the unique index), so it is never sent twice. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlert(alert: BudgetAlertEntity): Long
}
