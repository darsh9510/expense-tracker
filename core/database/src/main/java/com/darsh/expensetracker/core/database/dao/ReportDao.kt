package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.NetWorthSnapshotEntity
import kotlinx.coroutines.flow.Flow

/**
 * One entry for reports (v0.5). [reportDate] is the day it counts on: a refund linked to an expense counts on the
 * expense's date and in its category (spec 2.6); everything else on its own date.
 */
data class ReportEntryRow(
    val id: String,
    val type: String,
    val amountPaise: Long,
    val mySharePaise: Long,
    val date: String,
    val reportDate: String,
    val refundOfId: String?,
    val categoryId: String?,
    val subcategoryId: String?,
    val accountId: String?,
    val toAccountId: String?,
    val note: String?,
)

/** A category's name and look, for reports. Deleted ones are included, because old entries may still use them. */
data class ReportCategoryRow(val id: String, val name: String, val kind: String, val parentId: String?, val icon: String, val color: String, val isDeleted: Boolean)

/** An entry linked to a tag or a person, for report filters (spec 5.8). */
data class ReportLinkRow(val entryId: String, val otherId: String)

/** Something a report can be filtered by: an account, tag or person. */
data class ReportPickRow(val id: String, val name: String)

/** An account for net worth (spec 5.7). */
data class NwAccountRow(val id: String, val type: String, val openingBalancePaise: Long, val openingDate: String, val includeInNetWorth: Boolean)

/** An entry's account effect for net worth. */
data class NwMoveRow(val accountId: String?, val toAccountId: String?, val type: String, val direction: String?, val amountPaise: Long, val date: String)

/** A live ledger line for net worth. */
data class NwLineRow(val personId: String, val amountPaise: Long, val date: String)

/** A fund purchase or sale in an investment account, for live net worth (spec 6.7). */
data class NwHoldingRow(val accountId: String, val fundId: String, val kind: String, val date: String, val unitsX10000: Long, val amountPaise: Long)

/** One day's NAV of one of your funds. */
data class NwNavRow(val fundId: String, val date: String, val navX10000: Long)

/** Reads entries for the Reports tab. Nothing here writes. */
@Dao
interface ReportDao {
    /** Entries (not in Trash) that count on a day between [fromDate] and [toDate], both included. */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date,
               COALESCE(o.date, t.date) AS reportDate, t.refund_of_id AS refundOfId,
               COALESCE(o.category_id, t.category_id) AS categoryId,
               CASE WHEN o.id IS NULL THEN t.subcategory_id ELSE o.subcategory_id END AS subcategoryId,
               t.account_id AS accountId, t.to_account_id AS toAccountId, t.note
        FROM transactions t
        LEFT JOIN transactions o ON o.id = t.refund_of_id AND t.type = 'REFUND' AND o.is_deleted = 0
        WHERE t.is_deleted = 0 AND COALESCE(o.date, t.date) BETWEEN :fromDate AND :toDate
        """,
    )
    fun observeBetween(fromDate: String, toDate: String): Flow<List<ReportEntryRow>>

    /** Entries dated between two days by their own date, as the transaction list shows them, for export (spec 5.9). */
    @Query(
        """
        SELECT t.id, t.type, t.amount_paise AS amountPaise, t.my_share_paise AS mySharePaise, t.date,
               t.date AS reportDate, t.refund_of_id AS refundOfId,
               COALESCE(o.category_id, t.category_id) AS categoryId,
               CASE WHEN o.id IS NULL THEN t.subcategory_id ELSE o.subcategory_id END AS subcategoryId,
               t.account_id AS accountId, t.to_account_id AS toAccountId, t.note
        FROM transactions t
        LEFT JOIN transactions o ON o.id = t.refund_of_id AND t.type = 'REFUND' AND o.is_deleted = 0
        WHERE t.is_deleted = 0 AND t.date BETWEEN :fromDate AND :toDate
        """,
    )
    fun observeByOwnDate(fromDate: String, toDate: String): Flow<List<ReportEntryRow>>

    @Query("SELECT id, name, kind, parent_id AS parentId, icon, color, is_deleted AS isDeleted FROM categories")
    fun observeCategories(): Flow<List<ReportCategoryRow>>

    /** The date of your first entry, or null when there are none. */
    @Query("SELECT MIN(date) FROM transactions WHERE is_deleted = 0")
    fun observeFirstDate(): Flow<String?>

    /** Tags on entries dated between two days. */
    @Query(
        """
        SELECT tt.transaction_id AS entryId, tt.tag_id AS otherId FROM transaction_tags tt
        JOIN transactions t ON t.id = tt.transaction_id
        WHERE tt.is_deleted = 0 AND t.is_deleted = 0 AND t.date BETWEEN :fromDate AND :toDate
        """,
    )
    fun observeTagLinks(fromDate: String, toDate: String): Flow<List<ReportLinkRow>>

    /** People involved in entries dated between two days: loans and settle ups, who paid, splits and ledger lines. */
    @Query(
        """
        SELECT id AS entryId, person_id AS otherId FROM transactions
        WHERE is_deleted = 0 AND person_id IS NOT NULL AND date BETWEEN :fromDate AND :toDate
        UNION
        SELECT id AS entryId, paid_by_person_id AS otherId FROM transactions
        WHERE is_deleted = 0 AND paid_by_person_id IS NOT NULL AND date BETWEEN :fromDate AND :toDate
        UNION
        SELECT sp.transaction_id AS entryId, ss.person_id AS otherId FROM splits sp
        JOIN split_shares ss ON ss.split_id = sp.id
        JOIN transactions t ON t.id = sp.transaction_id
        WHERE sp.is_deleted = 0 AND ss.is_deleted = 0 AND ss.person_id IS NOT NULL AND t.is_deleted = 0
          AND t.date BETWEEN :fromDate AND :toDate
        UNION
        SELECT l.transaction_id AS entryId, l.person_id AS otherId FROM ledger_entries l
        JOIN transactions t ON t.id = l.transaction_id
        WHERE l.is_deleted = 0 AND t.is_deleted = 0 AND t.date BETWEEN :fromDate AND :toDate
        """,
    )
    fun observePersonLinks(fromDate: String, toDate: String): Flow<List<ReportLinkRow>>

    /** Accounts, archived ones included (they hold history). */
    @Query("SELECT id, name FROM accounts WHERE is_deleted = 0 ORDER BY sort_order, name")
    fun observeAccounts(): Flow<List<ReportPickRow>>

    @Query("SELECT id, name FROM tags WHERE is_deleted = 0 ORDER BY name")
    fun observeTags(): Flow<List<ReportPickRow>>

    @Query("SELECT id, name FROM people WHERE is_deleted = 0 ORDER BY name")
    fun observePeople(): Flow<List<ReportPickRow>>

    // ----- Net worth (spec 5.7) -----

    @Query(
        """
        SELECT id, type, opening_balance_paise AS openingBalancePaise, opening_date AS openingDate,
               include_in_net_worth AS includeInNetWorth
        FROM accounts WHERE is_deleted = 0
        """,
    )
    fun observeNwAccounts(): Flow<List<NwAccountRow>>

    @Query(
        """
        SELECT account_id AS accountId, to_account_id AS toAccountId, type, direction, amount_paise AS amountPaise, date
        FROM transactions WHERE is_deleted = 0 AND date <= :today
        """,
    )
    fun observeNwMoves(today: String): Flow<List<NwMoveRow>>

    /** Ledger lines that count: not deleted, and their entry (if any) isn't in Trash, the same as person balances. */
    @Query(
        """
        SELECT l.person_id AS personId, l.amount_paise AS amountPaise, l.date
        FROM ledger_entries l
        LEFT JOIN transactions t ON t.id = l.transaction_id
        JOIN people p ON p.id = l.person_id AND p.is_deleted = 0
        WHERE l.is_deleted = 0 AND l.date <= :today AND (l.transaction_id IS NULL OR t.is_deleted = 0)
        """,
    )
    fun observeNwLines(today: String): Flow<List<NwLineRow>>

    @Query("SELECT * FROM net_worth_snapshots WHERE is_deleted = 0")
    suspend fun snapshots(): List<NetWorthSnapshotEntity>

    @Upsert
    suspend fun upsertSnapshot(snapshot: NetWorthSnapshotEntity)

    /** Purchases and sales of funds that sit in an investment account (spec 6.7). */
    @Query(
        """
        SELECT f.account_id AS accountId, ft.fund_id AS fundId, ft.kind, ft.date, ft.units_x10000 AS unitsX10000, ft.amount_paise AS amountPaise
        FROM fund_transactions ft JOIN funds f ON f.id = ft.fund_id
        WHERE ft.is_deleted = 0 AND f.is_deleted = 0 AND f.account_id IS NOT NULL
        """,
    )
    fun observeNwHoldings(): Flow<List<NwHoldingRow>>

    /**
     * Each fund's last NAV in each month: net worth only values funds at month ends and today, so the other days
     * are not loaded (spec 9.5: ten years of daily NAVs). SQLite takes the other columns from the MAX row.
     */
    @Query(
        "SELECT fund_id AS fundId, MAX(nav_date) AS date, nav_x10000 AS navX10000 FROM nav_history " +
            "WHERE is_deleted = 0 GROUP BY fund_id, substr(nav_date, 1, 7)",
    )
    fun observeNwNavs(): Flow<List<NwNavRow>>
}
