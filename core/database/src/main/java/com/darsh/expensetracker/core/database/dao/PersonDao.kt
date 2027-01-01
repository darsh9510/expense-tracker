package com.darsh.expensetracker.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.PersonEntity
import com.darsh.expensetracker.core.common.AppDay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest

/** A person with where you stand with them and how many entries mention them. */
data class PersonWithBalance(
    @Embedded val person: PersonEntity,
    @ColumnInfo(name = "balance_paise") val balancePaise: Long,
    @ColumnInfo(name = "entry_count") val entryCount: Int,
)

/** People (spec 3.1) and their balances (spec 3.7). */
@Dao
interface PersonDao {
    /**
     * Everyone not deleted, archived included (the screen decides who to show).
     * The balance adds up their live ledger lines; a line whose entry is in Trash doesn't count, and a
     * planned one only from its own date (spec 21.1).
     * The entry count includes entries in Trash, because they can be restored.
     */
    @Query(
        """
        SELECT p.*,
            COALESCE((SELECT SUM(l.amount_paise) FROM ledger_entries l
                LEFT JOIN transactions t ON t.id = l.transaction_id
                WHERE l.person_id = p.id AND l.is_deleted = 0 AND l.date <= :today AND (l.transaction_id IS NULL OR t.is_deleted = 0)), 0) AS balance_paise,
            (SELECT COUNT(*) FROM ledger_entries l WHERE l.person_id = p.id AND l.is_deleted = 0)
            + (SELECT COUNT(*) FROM transactions t WHERE t.person_id = p.id OR t.paid_by_person_id = p.id) AS entry_count
        FROM people p
        WHERE p.is_deleted = 0
        """,
    )
    fun observeAllOn(today: String): Flow<List<PersonWithBalance>>

    /** Everyone, with their balance as of today. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeAll(): Flow<List<PersonWithBalance>> = AppDay.days().flatMapLatest { observeAllOn(it.toString()) }

    @Query("SELECT * FROM people WHERE id = :id")
    suspend fun get(id: String): PersonEntity?

    @Upsert
    suspend fun upsert(person: PersonEntity)
}
