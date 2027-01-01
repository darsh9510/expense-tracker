package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.CreditCardEntity
import kotlinx.coroutines.flow.Flow

/** One entry on a card, seen from the card's side (spec 4.2). [incoming] is true when the card is the "to" account. */
data class CardEntryRow(
    val accountId: String,
    val date: String,
    val type: String,
    val direction: String?,
    val amountPaise: Long,
    val incoming: Boolean,
)

/** Reads and writes `credit_cards` (docs/DATABASE.md section 3). */
@Dao
interface CreditCardDao {
    @Query("SELECT * FROM credit_cards WHERE account_id = :accountId AND is_deleted = 0 LIMIT 1")
    suspend fun forAccount(accountId: String): CreditCardEntity?

    @Query("SELECT * FROM credit_cards WHERE is_deleted = 0")
    fun observeAll(): Flow<List<CreditCardEntity>>

    @Query("SELECT * FROM credit_cards WHERE is_deleted = 0")
    suspend fun all(): List<CreditCardEntity>

    @Upsert
    suspend fun upsert(card: CreditCardEntity)

    /** Card entries from [since] to [today], so planned ones wait for their date (spec 21.1; spec 9.5: only recent months need each entry). */
    @Query(CARD_ENTRIES)
    fun observeEntries(since: String, today: String): Flow<List<CardEntryRow>>

    @Query(CARD_ENTRIES)
    suspend fun entries(since: String, today: String): List<CardEntryRow>
}

/**
 * Every live entry on a card account, from its opening date. Money out and money in are read separately, so each
 * half can use its own index (spec 9.5: an "OR" join read every entry for every card). An entry from a card to
 * itself counts once, as money in, as before.
 */
private const val CARD_OUT = """
    SELECT a.id AS accountId, t.date, t.type, t.direction, t.amount_paise AS amountPaise, 0 AS incoming
    FROM credit_cards c
    JOIN accounts a ON a.id = c.account_id
    JOIN transactions t ON t.account_id = a.id
    WHERE c.is_deleted = 0 AND a.is_deleted = 0 AND t.is_deleted = 0 AND t.date >= a.opening_date
      AND (t.to_account_id IS NULL OR t.to_account_id != a.id)
"""
private const val CARD_IN = """
    SELECT a.id AS accountId, t.date, t.type, t.direction, t.amount_paise AS amountPaise, 1 AS incoming
    FROM credit_cards c
    JOIN accounts a ON a.id = c.account_id
    JOIN transactions t ON t.to_account_id = a.id
    WHERE c.is_deleted = 0 AND a.is_deleted = 0 AND t.is_deleted = 0 AND t.date >= a.opening_date
"""
private const val CARD_ENTRIES = "$CARD_OUT AND t.date BETWEEN :since AND :today UNION ALL $CARD_IN AND t.date BETWEEN :since AND :today"
