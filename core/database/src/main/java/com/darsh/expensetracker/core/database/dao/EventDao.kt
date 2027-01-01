package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.EventEntity
import com.darsh.expensetracker.core.common.AppDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest

/** One bill in an event. */
data class EventBillRow(
    val id: String,
    val date: String,
    val note: String?,
    val categoryName: String?,
    val amountPaise: Long,
    val mySharePaise: Long,
    val paidByName: String?,
)

/** A person's part of an event: their share of its bills and their balance for it. */
data class EventPersonRow(
    val personId: String,
    val name: String,
    val sharePaise: Long,
    val balancePaise: Long,
)

/** Events such as "Goa trip" (spec 3.5). */
@Dao
interface EventDao {
    @Query("SELECT * FROM events WHERE is_deleted = 0")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun get(id: String): EventEntity?

    @Upsert
    suspend fun upsert(event: EventEntity)

    /** The entries (bills, loans, settle ups) marked with the event that aren't in Trash (D-45). */
    @Query(
        """
        SELECT t.id FROM transactions t
        WHERE t.is_deleted = 0 AND (
            t.id IN (SELECT transaction_id FROM splits WHERE event_id = :eventId AND is_deleted = 0)
            OR t.id IN (SELECT transaction_id FROM ledger_entries WHERE event_id = :eventId AND is_deleted = 0 AND transaction_id IS NOT NULL))
        """,
    )
    suspend fun entryIds(eventId: String): List<String>

    /** Takes the event off its splits (D-45). */
    @Query("UPDATE splits SET event_id = NULL, updated_at = :now, sync_status = 'PENDING' WHERE event_id = :eventId")
    suspend fun unlinkSplits(eventId: String, now: Long)

    /** Takes the event off its ledger lines (D-45). */
    @Query("UPDATE ledger_entries SET event_id = NULL, updated_at = :now, sync_status = 'PENDING' WHERE event_id = :eventId")
    suspend fun unlinkLedger(eventId: String, now: Long)

    /** The event's split bills that aren't in Trash, newest first. */
    @Query(
        """
        SELECT t.id, t.date, t.note, c.name AS categoryName, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise,
               pb.name AS paidByName
        FROM splits s
        JOIN transactions t ON t.id = s.transaction_id
        LEFT JOIN categories c ON c.id = t.category_id
        LEFT JOIN people pb ON pb.id = t.paid_by_person_id
        WHERE s.event_id = :eventId AND s.is_deleted = 0 AND t.is_deleted = 0
        ORDER BY t.date DESC, t.created_at DESC
        """,
    )
    fun observeBills(eventId: String): Flow<List<EventBillRow>>

    /**
     * Everyone in the event: their share of its bills, and their balance for it (its ledger lines:
     * bills, refunds, loans and settle ups marked with the event). Entries in Trash don't count,
     * and a planned one changes the balance only from its own date (spec 21.1).
     */
    @Query(
        """
        SELECT p.id AS personId, p.name,
            COALESCE((SELECT SUM(sh.share_paise) FROM split_shares sh
                JOIN splits s ON s.id = sh.split_id JOIN transactions t ON t.id = s.transaction_id
                WHERE sh.person_id = p.id AND sh.is_deleted = 0 AND s.event_id = :eventId AND s.is_deleted = 0 AND t.is_deleted = 0), 0) AS sharePaise,
            COALESCE((SELECT SUM(l.amount_paise) FROM ledger_entries l LEFT JOIN transactions t ON t.id = l.transaction_id
                WHERE l.person_id = p.id AND l.event_id = :eventId AND l.is_deleted = 0 AND l.date <= :today AND (l.transaction_id IS NULL OR t.is_deleted = 0)), 0) AS balancePaise
        FROM people p
        WHERE p.is_deleted = 0 AND (
            p.id IN (SELECT sh.person_id FROM split_shares sh JOIN splits s ON s.id = sh.split_id
                     WHERE s.event_id = :eventId AND s.is_deleted = 0 AND sh.is_deleted = 0)
            OR p.id IN (SELECT l.person_id FROM ledger_entries l WHERE l.event_id = :eventId AND l.is_deleted = 0))
        ORDER BY p.name COLLATE NOCASE
        """,
    )
    fun observePeopleOn(eventId: String, today: String): Flow<List<EventPersonRow>>

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observePeople(eventId: String): Flow<List<EventPersonRow>> = AppDay.days().flatMapLatest { observePeopleOn(eventId, it.toString()) }
}
