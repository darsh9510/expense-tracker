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

    @Query("SELECT id FROM transaction_tags WHERE transaction_id = :transactionId")
    suspend fun tagLinkIds(transactionId: String): List<String>

    /** Entries in Trash, most recently deleted first (spec 2.11). */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.refund_of_id AS refundOfId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor, a.name AS accountName, b.name AS toAccountName,
               t.deleted_at AS deletedAt
        FROM transactions t
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN accounts a ON a.id = t.account_id
        LEFT JOIN accounts b ON b.id = t.to_account_id
        WHERE t.is_deleted = 1
        ORDER BY t.deleted_at DESC, t.date DESC
        """,
    )
    fun observeTrash(): Flow<List<TrashListRow>>

    @Query("SELECT id FROM transactions WHERE is_deleted = 1")
    suspend fun trashIds(): List<String>

    /** Refunds of an expense that went to Trash in the same step as it ([deletedAt]). */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :expenseId AND is_deleted = 1 AND deleted_at = :deletedAt")
    suspend fun refundsTrashedWith(expenseId: String, deletedAt: Long): List<TransactionEntity>

    /** Every refund of an expense, live or in Trash. */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :expenseId AND type = 'REFUND'")
    suspend fun allRefundsOf(expenseId: String): List<TransactionEntity>

    /**
     * Entries between two dates (inclusive, "yyyy-MM-dd") that aren't in Trash, newest first.
     * Within a day, timed entries come first (latest on top) and entries without a time sort to the end (spec 2.4).
     */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date, t.time, t.note,
               t.refund_of_id AS refundOfId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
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
               t.refund_of_id AS refundOfId, t.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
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

    /**
     * Refunds of expenses dated between two days, whenever the refund itself arrived, with the
     * original expense's category. They lower the month the money was spent in (spec 2.6).
     */
    @Query(
        """
        SELECT r.id, r.type, r.amount_paise AS amountPaise, r.my_share_paise AS mySharePaise, r.date, r.time, r.note,
               r.refund_of_id AS refundOfId, o.category_id AS categoryId, c.name AS categoryName, s.name AS subcategoryName,
               c.icon AS categoryIcon, c.color AS categoryColor, a.name AS accountName, NULL AS toAccountName
        FROM transactions r
        JOIN transactions o ON o.id = r.refund_of_id
        LEFT JOIN categories c ON c.id = o.category_id
        LEFT JOIN categories s ON s.id = o.subcategory_id
        LEFT JOIN accounts a ON a.id = r.account_id
        WHERE r.is_deleted = 0 AND o.is_deleted = 0 AND r.type = 'REFUND' AND o.date BETWEEN :fromDate AND :toDate
        """,
    )
    fun observeRefundsOfExpensesBetween(fromDate: String, toDate: String): Flow<List<EntryListRow>>

    /** How much of an expense has been refunded so far, leaving out [exceptId] (the refund being edited). */
    @Query(
        """
        SELECT COALESCE(SUM(amount_paise), 0) FROM transactions
        WHERE refund_of_id = :expenseId AND type = 'REFUND' AND is_deleted = 0 AND id != :exceptId
        """,
    )
    suspend fun refundedSoFar(expenseId: String, exceptId: String): Long

    /** Live refunds of an expense, so they can go to Trash with it. */
    @Query("SELECT * FROM transactions WHERE refund_of_id = :expenseId AND type = 'REFUND' AND is_deleted = 0")
    suspend fun refundsOf(expenseId: String): List<TransactionEntity>

    /** Recent expenses up to [toDate], for picking the one a refund belongs to. */
    @Query(
        """
        SELECT * FROM transactions WHERE type = 'EXPENSE' AND is_deleted = 0 AND date <= :toDate
        ORDER BY date DESC, (time IS NULL) ASC, time DESC, created_at DESC LIMIT :limit
        """,
    )
    suspend fun recentExpenses(toDate: String, limit: Int): List<TransactionEntity>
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
    val refundOfId: String?,
    val categoryId: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val accountName: String?,
    val toAccountName: String?,
)

/** A row in Trash: the list row plus when it was deleted. */
data class TrashListRow(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val time: String?,
    val note: String?,
    val refundOfId: String?,
    val categoryId: String?,
    val categoryName: String?,
    val subcategoryName: String?,
    val categoryIcon: String?,
    val categoryColor: String?,
    val accountName: String?,
    val toAccountName: String?,
    val deletedAt: Long?,
)
