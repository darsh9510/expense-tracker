package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

/** An account with its live balance, worked out by the database (spec 2.1). */
data class AccountWithBalance(
    val id: String,
    val name: String,
    val type: String,
    val icon: String,
    val color: String,
    val openingBalancePaise: Long,
    val openingDate: String,
    val isArchived: Boolean,
    val sortOrder: Int,
    val balancePaise: Long,
    val entryCount: Int,
)

/** Reads and writes the `accounts` table (docs/DATABASE.md section 3). */
@Dao
interface AccountDao {

    /**
     * Every account that isn't in Trash, with its live balance (spec 2.1):
     * opening balance, plus income, refunds, transfers in and debts in, minus expenses,
     * transfers out and debts out. Only entries on or after the opening date that aren't in Trash count.
     */
    @Query(
        """
        SELECT a.id, a.name, a.type, a.icon, a.color,
               a.opening_balance_paise AS openingBalancePaise,
               a.opening_date AS openingDate,
               a.is_archived AS isArchived,
               a.sort_order AS sortOrder,
               a.opening_balance_paise + COALESCE((
                   SELECT SUM(CASE
                       WHEN t.account_id = a.id AND t.type IN ('INCOME', 'REFUND') THEN t.amount_paise
                       WHEN t.account_id = a.id AND t.type IN ('EXPENSE', 'TRANSFER') THEN -t.amount_paise
                       WHEN t.account_id = a.id AND t.type = 'DEBT' AND t.direction = 'IN' THEN t.amount_paise
                       WHEN t.account_id = a.id AND t.type = 'DEBT' AND t.direction = 'OUT' THEN -t.amount_paise
                       WHEN t.to_account_id = a.id AND t.type = 'TRANSFER' THEN t.amount_paise
                       ELSE 0 END)
                   FROM transactions t
                   WHERE t.is_deleted = 0 AND t.date >= a.opening_date
                     AND (t.account_id = a.id OR t.to_account_id = a.id)
               ), 0) AS balancePaise,
               (SELECT COUNT(*) FROM transactions t2
                 WHERE t2.is_deleted = 0 AND (t2.account_id = a.id OR t2.to_account_id = a.id)) AS entryCount
        FROM accounts a
        WHERE a.is_deleted = 0
        ORDER BY a.sort_order, a.created_at
        """,
    )
    fun observeWithBalances(): Flow<List<AccountWithBalance>>

    /** The same list, read once (for background jobs). */
    @Query(
        """
        SELECT a.id, a.name, a.type, a.icon, a.color,
               a.opening_balance_paise AS openingBalancePaise,
               a.opening_date AS openingDate,
               a.is_archived AS isArchived,
               a.sort_order AS sortOrder,
               a.opening_balance_paise + COALESCE((
                   SELECT SUM(CASE
                       WHEN t.account_id = a.id AND t.type IN ('INCOME', 'REFUND') THEN t.amount_paise
                       WHEN t.account_id = a.id AND t.type IN ('EXPENSE', 'TRANSFER') THEN -t.amount_paise
                       WHEN t.account_id = a.id AND t.type = 'DEBT' AND t.direction = 'IN' THEN t.amount_paise
                       WHEN t.account_id = a.id AND t.type = 'DEBT' AND t.direction = 'OUT' THEN -t.amount_paise
                       WHEN t.to_account_id = a.id AND t.type = 'TRANSFER' THEN t.amount_paise
                       ELSE 0 END)
                   FROM transactions t
                   WHERE t.is_deleted = 0 AND t.date >= a.opening_date
                     AND (t.account_id = a.id OR t.to_account_id = a.id)
               ), 0) AS balancePaise,
               (SELECT COUNT(*) FROM transactions t2
                 WHERE t2.is_deleted = 0 AND (t2.account_id = a.id OR t2.to_account_id = a.id)) AS entryCount
        FROM accounts a
        WHERE a.is_deleted = 0
        ORDER BY a.sort_order, a.created_at
        """,
    )
    suspend fun observeWithBalancesOnce(): List<AccountWithBalance>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun get(id: String): AccountEntity?

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM accounts")
    suspend fun nextSortOrder(): Int

    @Query("SELECT COUNT(*) FROM accounts WHERE is_deleted = 0 AND id != :exceptId AND name = :name COLLATE NOCASE")
    suspend fun countWithName(name: String, exceptId: String): Int

    /** Cash accounts you still have (spec 9.8: a starter Cash account only if there is none). */
    @Query("SELECT id FROM accounts WHERE is_deleted = 0 AND type = 'CASH' ORDER BY is_archived, sort_order")
    suspend fun cashIds(): List<String>

    @Upsert
    suspend fun upsert(account: AccountEntity)

    @Upsert
    suspend fun upsertAll(accounts: List<AccountEntity>)
}
