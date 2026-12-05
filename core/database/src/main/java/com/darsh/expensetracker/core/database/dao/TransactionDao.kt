package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import com.darsh.expensetracker.core.database.entity.TransactionEntity

/** Reads and writes the `transactions` table. Grows with each v0.2 feature. */
@Dao
interface TransactionDao {
    @Upsert
    suspend fun upsert(transaction: TransactionEntity)

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: String): TransactionEntity?

    /**
     * Removes an entry for good. Only used to undo saving a brand-new entry straight away,
     * before it was ever shown anywhere else. Everything else goes to Trash instead.
     */
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteForGood(id: String)

    @Query("DELETE FROM transaction_tags WHERE transaction_id = :transactionId")
    suspend fun deleteTagLinksForGood(transactionId: String)

    /**
     * Entries between two dates (inclusive, "yyyy-MM-dd") that aren't in Trash, newest first.
     * Within a day, timed entries come first (latest on top) and entries without a time sort to the end (spec 2.4).
     */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor,
               a.name AS accountName, b.name AS toAccountName
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        WHERE t.is_deleted = 0 AND t.date BETWEEN :fromDate AND :toDate
        ORDER BY t.date DESC, (t.time IS NULL) ASC, t.time DESC, t.created_at DESC
        """,
    )
    fun observeBetween(fromDate: String, toDate: String): Flow<List<EntryListRow>>

    /** The latest [limit] entries up to [toDate] (so planned future entries don't crowd Home). */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor,
               a.name AS accountName, b.name AS toAccountName
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        WHERE t.is_deleted = 0 AND t.date <= :toDate
        ORDER BY t.date DESC, (t.time IS NULL) ASC, t.time DESC, t.created_at DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(toDate: String, limit: Int): Flow<List<EntryListRow>>
}

/** One row of the entry list, with the names it shows (spec 2.13). */
data class EntryListRow(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val time: String?,
    val note: String?,
    val categoryId: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val accountName: String?,
    val toAccountName: String?,
)
