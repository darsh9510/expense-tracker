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

    /** Every live entry on a card account, from its opening date. */
    @Query(
        """
        SELECT a.id AS accountId, t.date, t.type, t.direction, t.amount_paise AS amountPaise,
               COALESCE(t.to_account_id = a.id, 0) AS incoming
        FROM credit_cards c
        JOIN accounts a ON a.id = c.account_id
        JOIN transactions t ON (t.account_id = a.id OR t.to_account_id = a.id)
        WHERE c.is_deleted = 0 AND a.is_deleted = 0 AND t.is_deleted = 0 AND t.date >= a.opening_date
        """,
    )
    fun observeEntries(): Flow<List<CardEntryRow>>

    @Query(
        """
        SELECT a.id AS accountId, t.date, t.type, t.direction, t.amount_paise AS amountPaise,
               COALESCE(t.to_account_id = a.id, 0) AS incoming
        FROM credit_cards c
        JOIN accounts a ON a.id = c.account_id
        JOIN transactions t ON (t.account_id = a.id OR t.to_account_id = a.id)
        WHERE c.is_deleted = 0 AND a.is_deleted = 0 AND t.is_deleted = 0 AND t.date >= a.opening_date
        """,
    )
    suspend fun entries(): List<CardEntryRow>
}
