package com.darsh.expensetracker.feature.sync.data

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.sync.CloudTables
import com.darsh.expensetracker.feature.sync.domain.LocalRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

/** One phone row on its way up: its values, and the `updated_at` it had when it was read. */
class OutgoingRow(val id: String, val updatedAt: Long, val json: JSONObject)

/**
 * The phone side of sync (spec 7.4): reads pending rows, marks them uploaded, and writes downloaded rows,
 * for any synced table. Works on raw rows, so a new column syncs without code changes.
 */
class LocalTables @Inject constructor(private val db: AppDatabase) {
    private val sql: SupportSQLiteDatabase get() = db.openHelper.writableDatabase
    private val columnCache = mutableMapOf<String, List<String>>()

    fun columns(table: String): List<String> = columnCache.getOrPut(table) {
        sql.query("PRAGMA table_info(`$table`)").use { c -> buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }
    }

    /** Rows that only this phone keeps never go up: this phone's own settings. */
    private fun uploadFilter(table: String) = if (table == "settings") " AND scope != 'DEVICE'" else ""

    /** Up to [limit] rows waiting to go up, as the cloud wants them: no phone-only columns, and [userId] as owner. */
    fun pending(table: String, userId: String, limit: Int, afterId: String): List<OutgoingRow> {
        // The next batch in id order, after the last one sent. One value only: SQLite allows 999 per query.
        return sql.query(
            "SELECT * FROM `$table` WHERE sync_status = 'PENDING'${uploadFilter(table)} AND id > ? ORDER BY id LIMIT $limit",
            arrayOf<Any>(afterId),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val json = JSONObject()
                    for (i in 0 until c.columnCount) {
                        val name = c.getColumnName(i)
                        if (CloudTables.isPhoneOnly(table, name)) continue
                        json.put(name, if (name == "user_id") userId else value(c, i))
                    }
                    add(OutgoingRow(json.getString("id"), json.getLong("updated_at"), json))
                }
            }
        }
    }

    /**
     * Makes every row yours (spec 7.5): rows made before you signed in say `local`.
     * They are all still pending, because nothing was ever uploaded before v0.7.
     */
    fun claim(userId: String) = db.runInTransaction {
        CloudTables.SYNC_ORDER.forEach { sql.execSQL("UPDATE `$it` SET user_id = ? WHERE user_id != ?", arrayOf<Any>(userId, userId)) }
    }

    /** Whether you have entered anything on this phone: an account or an entry (spec 7.6). */
    fun hasOwnData(): Boolean = count("SELECT (SELECT COUNT(*) FROM accounts) + (SELECT COUNT(*) FROM transactions)") > 0

    /**
     * Clears what a fresh install made by itself (starter categories, this month's snapshot), so a restore
     * brings back exactly what the cloud has (spec 7.6). This phone's own settings stay.
     */
    fun clearForRestore() = db.runInTransaction {
        CloudTables.SYNC_ORDER.forEach { t -> sql.execSQL(if (t == "settings") "DELETE FROM settings WHERE scope != 'DEVICE'" else "DELETE FROM `$t`") }
        sql.execSQL("DELETE FROM sync_state")
        sql.execSQL("DELETE FROM sync_tombstones")
    }

    /** Whether no table has been downloaded yet. */
    fun neverDownloaded(): Boolean = count("SELECT COUNT(*) FROM sync_state WHERE last_pulled_at > 0") == 0

    /** Marks a row uploaded, unless it was changed again while it was going up. */
    fun markUploaded(table: String, rows: List<OutgoingRow>) = db.runInTransaction {
        rows.forEach { sql.execSQL("UPDATE `$table` SET sync_status = 'SYNCED' WHERE id = ? AND updated_at = ? AND sync_status = 'PENDING'", arrayOf<Any>(it.id, it.updatedAt)) }
    }

    /** How many changes are waiting to go up, deletions included (spec 7.7). */
    fun pendingCount(): Int =
        CloudTables.SYNC_ORDER.sumOf { t -> count("SELECT COUNT(*) FROM `$t` WHERE sync_status = 'PENDING'${uploadFilter(t)}") } +
            count("SELECT COUNT(*) FROM sync_tombstones")

    /** The waiting count, again whenever any synced table changes. */
    fun observePendingCount(): Flow<Int> =
        db.invalidationTracker.createFlow(*(CloudTables.SYNC_ORDER + "sync_tombstones").toTypedArray())
            .map { pendingCount() }
            .flowOn(Dispatchers.IO)

    /** Rows deleted for good on this phone that the cloud still has, by table. */
    fun tombstones(): Map<String, List<String>> = sql.query("SELECT table_name, row_id FROM sync_tombstones").use { c ->
        buildMap<String, MutableList<String>> { while (c.moveToNext()) getOrPut(c.getString(0)) { mutableListOf() }.add(c.getString(1)) }
    }

    fun clearTombstones(table: String, ids: List<String>) = db.runInTransaction {
        ids.forEach { sql.execSQL("DELETE FROM sync_tombstones WHERE table_name = ? AND row_id = ?", arrayOf<Any>(table, it)) }
    }

    fun lastPulledAt(table: String): Long =
        sql.query("SELECT last_pulled_at FROM sync_state WHERE table_name = ?", arrayOf(table)).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    fun setLastPulledAt(table: String, at: Long) = sql.execSQL(
        "INSERT INTO sync_state (table_name, last_pulled_at, last_pushed_at) VALUES (?, ?, 0) " +
            "ON CONFLICT(table_name) DO UPDATE SET last_pulled_at = excluded.last_pulled_at",
        arrayOf<Any>(table, at),
    )

    fun setLastPushedAt(table: String, at: Long) = sql.execSQL(
        "INSERT INTO sync_state (table_name, last_pulled_at, last_pushed_at) VALUES (?, 0, ?) " +
            "ON CONFLICT(table_name) DO UPDATE SET last_pushed_at = excluded.last_pushed_at",
        arrayOf<Any>(table, at),
    )

    /** Writes downloaded rows that win (see [decide]). Returns how many were written. */
    fun applyDownloaded(table: String, rows: JSONArray, decide: (LocalRow?, Long, Boolean) -> Boolean): Int {
        val local = columns(table)
        val uniques = uniqueIndexes(table)
        val deletedHere = tombstones()[table].orEmpty().toSet()
        var written = 0
        db.runInTransaction {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val id = row.getString("id")
                if (table == "settings" && row.optString("scope") == "DEVICE") continue
                val remoteUpdatedAt = row.getLong("updated_at")
                if (!decide(localRow(table, id), remoteUpdatedAt, id in deletedHere)) continue
                // Another row with the same unique values (such as a setting's key) gives way to the newer one.
                var blocked = false
                for (index in uniques) {
                    if (index.any { !row.has(it) }) continue
                    val where = index.joinToString(" AND ") { "`$it` IS ?" }
                    val args = index.map { valueOf(row.get(it)) } + id
                    sql.query("SELECT id, updated_at FROM `$table` WHERE $where AND id != ?", args.toTypedArray()).use { c ->
                        while (c.moveToNext()) {
                            if (c.getLong(1) > remoteUpdatedAt) blocked = true
                        }
                    }
                    if (!blocked) sql.execSQL("DELETE FROM `$table` WHERE $where AND id != ?", args.toTypedArray())
                }
                if (blocked) continue
                val cols = local.filter { row.has(it) && !CloudTables.isPhoneOnly(table, it) }
                val values = cols.map { valueOf(row.get(it)) } + "SYNCED"
                sql.execSQL(
                    "INSERT INTO `$table` (" + (cols + "sync_status").joinToString { "`$it`" } + ") VALUES (" + values.joinToString { "?" } + ") " +
                        "ON CONFLICT(id) DO UPDATE SET " + (cols - "id" + "sync_status").joinToString { "`$it` = excluded.`$it`" },
                    values.toTypedArray(),
                )
                written++
            }
        }
        return written
    }

    private fun localRow(table: String, id: String): LocalRow? =
        sql.query("SELECT updated_at, sync_status FROM `$table` WHERE id = ?", arrayOf(id)).use { c ->
            if (c.moveToFirst()) LocalRow(c.getLong(0), c.getString(1) == "PENDING") else null
        }

    /** The columns of each unique index other than the id. */
    private fun uniqueIndexes(table: String): List<List<String>> =
        sql.query("PRAGMA index_list(`$table`)").use { c ->
            buildList {
                while (c.moveToNext()) {
                    if (c.getInt(c.getColumnIndexOrThrow("unique")) == 1) add(c.getString(c.getColumnIndexOrThrow("name")))
                }
            }
        }.map { name ->
            sql.query("PRAGMA index_info(`$name`)").use { c -> buildList { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) } }
        }.filter { it != listOf("id") }

    private fun count(q: String): Int = sql.query(q).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    private fun value(c: Cursor, i: Int): Any = when (c.getType(i)) {
        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
        else -> c.getString(i)
    }

    private fun valueOf(v: Any?): Any? = when (v) {
        null, JSONObject.NULL -> null
        is Int -> v.toLong()
        is Boolean -> if (v) 1L else 0L
        else -> v
    }
}
