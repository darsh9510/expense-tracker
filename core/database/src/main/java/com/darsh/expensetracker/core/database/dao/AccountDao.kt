package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.common.AppDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import java.time.LocalDate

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

/**
 * Each account with its live balance and entry count (spec 2.1). Money going out and coming in are added up
 * separately, so each half can use its own index: with ten years of entries this is many times quicker (spec 9.5).
 */
private const val BALANCES_OF = """
    SELECT a.id, a.name, a.type, a.icon, a.color,
           a.opening_balance_paise AS openingBalancePaise,
           a.opening_date AS openingDate,
           a.is_archived AS isArchived,
           a.sort_order AS sortOrder,
           a.opening_balance_paise + COALESCE((
               SELECT SUM(CASE
                   WHEN t.type IN ('INCOME', 'REFUND') THEN t.amount_paise
                   WHEN t.type IN ('EXPENSE', 'TRANSFER') THEN -t.amount_paise
                   WHEN t.type IN ('DEBT', 'ADJUSTMENT') AND t.direction = 'IN' THEN t.amount_paise
                   WHEN t.type IN ('DEBT', 'ADJUSTMENT') AND t.direction = 'OUT' THEN -t.amount_paise
                   ELSE 0 END)
               FROM transactions t
               WHERE t.account_id = a.id AND t.date >= a.opening_date AND t.date <= :today AND t.is_deleted = 0
           ), 0) + COALESCE((
               SELECT SUM(t.amount_paise)
               FROM transactions t
               WHERE t.to_account_id = a.id AND t.type = 'TRANSFER' AND t.date >= a.opening_date AND t.date <= :today AND t.is_deleted = 0
                 AND (t.account_id IS NULL OR t.account_id != a.id)
           ), 0) AS balancePaise,
           (SELECT COUNT(*) FROM transactions t2 WHERE t2.account_id = a.id AND t2.is_deleted = 0) +
           (SELECT COUNT(*) FROM transactions t3 WHERE t3.to_account_id = a.id AND t3.is_deleted = 0
                AND (t3.account_id IS NULL OR t3.account_id != a.id)) AS entryCount
    FROM accounts a
    WHERE a.is_deleted = 0
"""

private const val IN_ORDER = " ORDER BY a.sort_order, a.created_at"
private const val BALANCES = BALANCES_OF + IN_ORDER

/** Only credit cards: card screens and bills due don't need every bank account's balance (spec 9.5 speed). */
private const val CARD_BALANCES = BALANCES_OF + " AND a.type = 'CREDIT_CARD'" + IN_ORDER

/** An entry dated before its account's opening date, so it doesn't count in the balance (spec 10.1). */
data class EarlyEntry(
    val id: String,
    val date: String,
    val type: String,
    val amountPaise: Long,
    val note: String?,
    val categoryName: String?,
)

/** Reads and writes the `accounts` table (docs/DATABASE.md section 3). */
@Dao
interface AccountDao {

    /**
     * Every account that isn't in Trash, with its live balance (spec 2.1):
     * opening balance, plus income, refunds, transfers in and debts in, minus expenses,
     * transfers out and debts out. Only entries on or after the opening date that aren't in Trash count, and a
     * planned entry only from its own date (spec 21.1).
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeWithBalances(): Flow<List<AccountWithBalance>> = AppDay.days().flatMapLatest { observeWithBalancesOn(it.toString()) }

    /** The balances at the end of [today] ("yyyy-MM-dd"). */
    @Query(BALANCES)
    fun observeWithBalancesOn(today: String): Flow<List<AccountWithBalance>>

    /** The same list, read once (for background jobs). */
    @Query(BALANCES)
    suspend fun observeWithBalancesOnce(today: String = LocalDate.now().toString()): List<AccountWithBalance>

    /** Credit cards only, with their live balance, read once. */
    @Query(CARD_BALANCES)
    suspend fun cardsWithBalancesOnce(today: String = LocalDate.now().toString()): List<AccountWithBalance>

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

    /**
     * Entries on [accountId] (as its account, or as the "to" account of a transfer) dated before [before],
     * oldest first, Trash left out (spec 10.1).
     */
    @Query(
        """
        SELECT t.id, t.date, t.type, t.amount_paise AS amountPaise, t.note, c.name AS categoryName
        FROM transactions t LEFT JOIN categories c ON c.id = t.category_id
        WHERE t.is_deleted = 0 AND t.date < :before AND t.account_id = :accountId
        UNION ALL
        SELECT t.id, t.date, t.type, t.amount_paise AS amountPaise, t.note, c.name AS categoryName
        FROM transactions t LEFT JOIN categories c ON c.id = t.category_id
        WHERE t.is_deleted = 0 AND t.date < :before AND t.to_account_id = :accountId AND t.type = 'TRANSFER'
          AND (t.account_id IS NULL OR t.account_id != :accountId)
        ORDER BY date
        """,
    )
    suspend fun entriesBefore(accountId: String, before: String): List<EarlyEntry>
}
