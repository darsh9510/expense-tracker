package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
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
data class ReportCategoryRow(val id: String, val name: String, val kind: String, val parentId: String?, val icon: String, val color: String)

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

    @Query("SELECT id, name, kind, parent_id AS parentId, icon, color FROM categories")
    fun observeCategories(): Flow<List<ReportCategoryRow>>

    /** The date of your first entry, or null when there are none. */
    @Query("SELECT MIN(date) FROM transactions WHERE is_deleted = 0")
    fun observeFirstDate(): Flow<String?>
}
