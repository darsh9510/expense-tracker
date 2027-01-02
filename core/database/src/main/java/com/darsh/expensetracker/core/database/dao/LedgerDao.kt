package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.LedgerEntryEntity
import com.darsh.expensetracker.core.common.AppDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest

/** One line of a person's history (spec 3.7), with what it came from. */
data class PersonHistoryRow(
    val id: String,
    val amountPaise: Long,
    val kind: String,
    val date: String,
    val createdAt: Long,
    val note: String?,
    val transactionId: String?,
    val entryType: String?,
    val entryNote: String?,
    val entryAmountPaise: Long?,
    val categoryName: String?,
    val eventName: String?,
    val subcategoryName: String? = null,
    val eventId: String? = null,
)

/** The "who owes whom" lines (spec 3.2). */
@Dao
interface LedgerDao {
    /** An entry's live lines. */
    @Query("SELECT * FROM ledger_entries WHERE transaction_id = :transactionId AND is_deleted = 0")
    suspend fun forEntry(transactionId: String): List<LedgerEntryEntity>

    /** A person's lines that count towards their balance: not removed, their entry not in Trash, and not
     * planned for after [today] (spec 21.1). Newest first. */
    @Query(
        """
        SELECT l.* FROM ledger_entries l LEFT JOIN transactions t ON t.id = l.transaction_id
        WHERE l.person_id = :personId AND l.is_deleted = 0 AND l.date <= :today AND (l.transaction_id IS NULL OR t.is_deleted = 0)
        ORDER BY l.date DESC, l.created_at DESC
        """,
    )
    fun observeForPersonOn(personId: String, today: String): Flow<List<LedgerEntryEntity>>

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeForPerson(personId: String): Flow<List<LedgerEntryEntity>> = AppDay.days().flatMapLatest { observeForPersonOn(personId, it.toString()) }

    /** A person's history (spec 3.7): lines that count, oldest first, with their entry, category and event. */
    @Query(
        """
        SELECT l.id, l.amount_paise AS amountPaise, l.kind, l.date, l.created_at AS createdAt, l.note,
               l.transaction_id AS transactionId, t.type AS entryType, t.note AS entryNote, t.amount_paise AS entryAmountPaise,
               c.name AS categoryName, e.name AS eventName, l.event_id AS eventId, s.name AS subcategoryName
        FROM ledger_entries l
        LEFT JOIN transactions t ON t.id = l.transaction_id
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN categories s ON s.id = t.subcategory_id
        LEFT JOIN events e ON e.id = l.event_id
        WHERE l.person_id = :personId AND l.is_deleted = 0 AND l.date <= :today AND (l.transaction_id IS NULL OR t.is_deleted = 0)
        ORDER BY l.date, l.created_at
        """,
    )
    fun observeHistoryOn(personId: String, today: String): Flow<List<PersonHistoryRow>>

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeHistory(personId: String): Flow<List<PersonHistoryRow>> = AppDay.days().flatMapLatest { observeHistoryOn(personId, it.toString()) }

    @Query("SELECT * FROM ledger_entries WHERE id IN (:ids)")
    suspend fun get(ids: List<String>): List<LedgerEntryEntity>

    @Upsert
    suspend fun upsert(lines: List<LedgerEntryEntity>)

    /** Removes lines (kept as deleted rows, for sync). */
    @Query("UPDATE ledger_entries SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING' WHERE id IN (:ids)")
    suspend fun remove(ids: List<String>, now: Long)
}
