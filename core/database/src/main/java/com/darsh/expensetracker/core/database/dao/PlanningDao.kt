package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.BudgetAlertEntity
import com.darsh.expensetracker.core.database.entity.BudgetEntity
import com.darsh.expensetracker.core.database.entity.GoalContributionEntity
import com.darsh.expensetracker.core.database.entity.SavingsGoalEntity
import kotlinx.coroutines.flow.Flow

/** An alert already sent: which budget row, which month and which level (80 or 100). */
data class SentAlertRow(val budgetId: String, val month: String, val level: Int)

/** A goal's saved total, and what was added in the month asked for (spec 6.2). */
data class GoalTotalRow(val goalId: String, val savedPaise: Long, val addedInMonthPaise: Long)

/** Something that counts towards 80C (spec 6.8): an entry with an 80C tag (or a refund of one), or an ELSS purchase. */
data class TaxItemRow(val id: String, val kind: String, val type: String, val name: String, val date: String, val paise: Long, val refundOfId: String?)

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

    // ----- Savings goals (spec 6.2) -----

    @Query("SELECT * FROM savings_goals WHERE is_deleted = 0 ORDER BY created_at")
    fun observeGoals(): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE id = :id AND is_deleted = 0")
    suspend fun goal(id: String): SavingsGoalEntity?

    @Upsert
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    /** Each goal's total, and what was added (not taken back) between two days. */
    @Query(
        """
        SELECT goal_id AS goalId, SUM(amount_paise) AS savedPaise,
               SUM(CASE WHEN amount_paise > 0 AND date BETWEEN :fromDate AND :toDate THEN amount_paise ELSE 0 END) AS addedInMonthPaise
        FROM goal_contributions WHERE is_deleted = 0 GROUP BY goal_id
        """,
    )
    fun observeGoalTotals(fromDate: String, toDate: String): Flow<List<GoalTotalRow>>

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM goal_contributions WHERE goal_id = :goalId AND is_deleted = 0")
    suspend fun goalSaved(goalId: String): Long

    @Query("SELECT * FROM goal_contributions WHERE goal_id = :goalId AND is_deleted = 0 ORDER BY date DESC, created_at DESC")
    fun observeContributions(goalId: String): Flow<List<GoalContributionEntity>>

    @Upsert
    suspend fun upsertContribution(contribution: GoalContributionEntity)

    // ----- 80C (spec 6.8) -----

    /**
     * Entries between two days that have an 80C tag, and refunds of such entries (on the refund's own date), each once
     * however many 80C tags it has. Your share only. Plus purchases of tax saving (ELSS) funds.
     */
    @Query(
        """
        SELECT t.id, 'ENTRY' AS kind, t.type, COALESCE(t.note, '') AS name, t.date, t.my_share_paise AS paise, t.refund_of_id AS refundOfId
        FROM transactions t
        WHERE t.is_deleted = 0 AND t.date BETWEEN :fromDate AND :toDate AND t.type IN ('EXPENSE', 'TRANSFER', 'REFUND')
          AND EXISTS (
            SELECT 1 FROM transaction_tags tt JOIN tags g ON g.id = tt.tag_id
            WHERE tt.is_deleted = 0 AND g.is_deleted = 0 AND g.tax_section = '80C'
              AND tt.transaction_id = CASE WHEN t.type = 'REFUND' AND t.refund_of_id IS NOT NULL THEN t.refund_of_id ELSE t.id END
          )
        UNION ALL
        SELECT ft.id, 'ELSS' AS kind, ft.kind AS type, f.name, ft.date, ft.amount_paise AS paise, NULL AS refundOfId
        FROM fund_transactions ft JOIN funds f ON f.id = ft.fund_id
        WHERE ft.is_deleted = 0 AND f.is_deleted = 0 AND f.is_elss = 1 AND ft.kind = 'BUY' AND ft.date BETWEEN :fromDate AND :toDate
        """,
    )
    fun observeTaxItems(fromDate: String, toDate: String): Flow<List<TaxItemRow>>
}
