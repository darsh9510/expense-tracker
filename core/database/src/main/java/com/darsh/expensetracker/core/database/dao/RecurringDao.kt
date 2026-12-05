package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.RecurringRuleEntity
import kotlinx.coroutines.flow.Flow

/** Recurring rules (spec 2.7). */
@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_rules WHERE is_deleted = 0 ORDER BY is_paused, next_date, name COLLATE NOCASE")
    fun observeAll(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE id = :id")
    suspend fun get(id: String): RecurringRuleEntity?

    /** Live, unpaused rules with an entry due on or before [today]. */
    @Query("SELECT * FROM recurring_rules WHERE is_deleted = 0 AND is_paused = 0 AND next_date <= :today")
    suspend fun due(today: String): List<RecurringRuleEntity>

    @Upsert
    suspend fun upsert(rule: RecurringRuleEntity)

    /** Moves a rule on to its next date. */
    @Query("UPDATE recurring_rules SET next_date = :nextDate, updated_at = :now, sync_status = 'PENDING' WHERE id = :id")
    suspend fun setNextDate(id: String, nextDate: String, now: Long)

    /**
     * Whether the rule already made an entry on [date], even one since moved to Trash.
     * The job checks this before every entry, so nothing is ever made twice.
     */
    @Query("SELECT COUNT(*) FROM transactions WHERE recurring_rule_id = :ruleId AND date = :date")
    suspend fun entriesOn(ruleId: String, date: String): Int
}
