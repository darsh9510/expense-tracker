package com.darsh.expensetracker.core.database.glance

import com.darsh.expensetracker.core.database.AppDatabase

/** One line of Settings > Your data > Your data at a glance (spec 10.3). */
data class GlanceCount(val label: String, val count: Int)

/** Counts of what you have, to compare before and after a restore (spec 10.3). Deleted rows are not counted. */
data class DataGlance(
    val counts: List<GlanceCount>,
    val oldestEntry: String?,
    val newestEntry: String?,
    val balancesPaise: Long,
)

object DataGlances {
    /** What is counted, in the order shown, and the table each count comes from. */
    val LINES = listOf(
        "Entries" to "transactions",
        "Accounts" to "accounts",
        "Categories" to "categories",
        "People" to "people",
        "Events" to "events",
        "Recurring schedules" to "recurring_rules",
        "SIPs" to "sips",
        "Budgets" to "budgets",
        "Goals" to "savings_goals",
        "Subscriptions" to "subscriptions",
        "AI reports" to "ai_reports",
    )

    /** Reads the counts. Call it away from the main thread. */
    suspend fun read(db: AppDatabase): DataGlance {
        val sql = db.openHelper.readableDatabase
        val counts = LINES.map { (label, table) ->
            GlanceCount(label, sql.query("SELECT COUNT(*) FROM `$table` WHERE is_deleted = 0").use { it.moveToFirst(); it.getInt(0) })
        }
        val (oldest, newest) = sql.query("SELECT MIN(date), MAX(date) FROM transactions WHERE is_deleted = 0").use {
            it.moveToFirst()
            (if (it.isNull(0)) null else it.getString(0)) to (if (it.isNull(1)) null else it.getString(1))
        }
        val balances = db.accountDao().observeWithBalancesOnce().sumOf { it.balancePaise }
        return DataGlance(counts, oldest, newest, balances)
    }
}
