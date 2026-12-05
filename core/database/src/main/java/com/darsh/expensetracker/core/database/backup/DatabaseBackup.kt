package com.darsh.expensetracker.core.database.backup

import android.database.Cursor
import android.util.Base64
import com.darsh.expensetracker.core.common.BackupCrypto
import com.darsh.expensetracker.core.database.AppDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What a backup holds, shown before restoring it (spec 2.14). */
data class BackupSummary(val createdAt: Long, val databaseVersion: Int, val entries: Int, val accounts: Int)

/** A backup that has been opened with its password and checked, ready to restore. */
class OpenedBackup internal constructor(val summary: BackupSummary, internal val content: JSONObject)

class BackupTooNewException : Exception("This backup is from a newer version of the app. Update the app first.")

/**
 * Backup and restore of the whole database (spec 2.14).
 *
 * A backup is every table's rows, written out as data and locked with [BackupCrypto]. Restoring
 * deletes every row and puts the backup's rows back, in one step: if anything fails, nothing changes.
 * Database changes only ever add tables and optional columns (D-06), so a backup from an older version
 * fits the newer tables as they are; a backup from a newer version is refused.
 *
 * [safetyFile] is where the copy of the current data is kept before a restore, locked with [safetyKey]
 * (the phone's own database key, never the backup password).
 */
class DatabaseBackup(
    private val db: AppDatabase,
    private val safetyFile: File,
    private val safetyKey: () -> CharArray,
    private val rounds: Int = BackupCrypto.DEFAULT_ROUNDS,
) {
    /** The whole database as a locked backup file. */
    fun create(password: CharArray, now: Long = System.currentTimeMillis()): ByteArray {
        var dump: JSONObject? = null
        db.runInTransaction { dump = dump(AppDatabase.VERSION, now) { sql -> db.openHelper.readableDatabase.query(sql) } }
        return BackupCrypto.encrypt(dump!!.toString().toByteArray(Charsets.UTF_8), password, rounds)
    }

    /**
     * Opens and checks a backup. Throws [BackupCrypto.WrongPasswordException], [BackupCrypto.NotABackupException]
     * or [BackupTooNewException]. Nothing changes until [restore].
     */
    fun open(file: ByteArray, password: CharArray): OpenedBackup {
        val content = try {
            JSONObject(String(BackupCrypto.decrypt(file, password), Charsets.UTF_8))
        } catch (e: org.json.JSONException) {
            throw BackupCrypto.NotABackupException()
        }
        if (content.optString("app") != APP) throw BackupCrypto.NotABackupException()
        val version = content.getInt("database_version")
        if (version > AppDatabase.VERSION) throw BackupTooNewException()
        return OpenedBackup(summarise(content), content)
    }

    /**
     * Replaces everything with the backup. First keeps a copy of the current data in [safetyFile],
     * so [undoRestore] can bring it back.
     */
    fun restore(backup: OpenedBackup, now: Long = System.currentTimeMillis()) {
        safetyFile.parentFile?.mkdirs()
        safetyFile.writeBytes(create(safetyKey(), now))
        replaceAll(backup.content)
    }

    /** Whether there is a copy from before the last restore. */
    fun canUndoRestore(): Boolean = safetyFile.exists()

    /** Puts back the data from before the last restore. */
    fun undoRestore() {
        val backup = open(safetyFile.readBytes(), safetyKey())
        replaceAll(backup.content)
        safetyFile.delete()
    }

    private fun replaceAll(content: JSONObject) {
        val tables = content.getJSONObject("tables")
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            val current = tableNames { q -> sql.query(q) }
            current.forEach { sql.execSQL("DELETE FROM `$it`") }
            for (table in current) {
                val data = tables.optJSONObject(table) ?: continue
                val columns = data.getJSONArray("columns").let { a -> List(a.length()) { a.getString(it) } }
                val existing = sql.query("PRAGMA table_info(`$table`)").use { c ->
                    buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
                }
                // An older backup has fewer columns: the newer ones are left empty (D-06).
                val keep = columns.indices.filter { columns[it] in existing }
                val insert = "INSERT INTO `$table` (" + keep.joinToString { "`${columns[it]}`" } + ") VALUES (" +
                    keep.joinToString { "?" } + ")"
                val rows = data.getJSONArray("rows")
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONArray(i)
                    sql.execSQL(insert, keep.map { valueOf(row.get(it)) }.toTypedArray())
                }
            }
            // The search index is rebuilt from the restored notes.
            if (sql.query("SELECT 1 FROM sqlite_master WHERE name = 'transactions_fts'").use { it.moveToFirst() }) {
                sql.execSQL("INSERT INTO transactions_fts(transactions_fts) VALUES ('rebuild')")
            }
        }
    }

    companion object {
        private const val APP = "expense-tracker"

        /** Tables that are rebuilt by the app, not data: the search index and Room's own bookkeeping. */
        private const val TABLES =
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' " +
                "AND name NOT LIKE 'transactions_fts%' AND name NOT IN ('android_metadata', 'room_master_table') ORDER BY name"

        internal fun tableNames(query: (String) -> Cursor): List<String> =
            query(TABLES).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

        /** Every table's rows as data. [query] reads from the database being backed up. */
        internal fun dump(databaseVersion: Int, now: Long, query: (String) -> Cursor): JSONObject {
            val tables = JSONObject()
            for (table in tableNames(query)) {
                query("SELECT * FROM `$table`").use { c ->
                    val rows = JSONArray()
                    while (c.moveToNext()) {
                        val row = JSONArray()
                        for (i in 0 until c.columnCount) {
                            row.put(
                                when (c.getType(i)) {
                                    Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                                    Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                                    Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                                    Cursor.FIELD_TYPE_BLOB -> JSONObject().put("base64", Base64.encodeToString(c.getBlob(i), Base64.NO_WRAP))
                                    else -> c.getString(i)
                                },
                            )
                        }
                        rows.put(row)
                    }
                    tables.put(table, JSONObject().put("columns", JSONArray(c.columnNames.toList())).put("rows", rows))
                }
            }
            return JSONObject()
                .put("app", APP)
                .put("database_version", databaseVersion)
                .put("created_at", now)
                .put("tables", tables)
        }

        private fun valueOf(v: Any?): Any? = when (v) {
            null, JSONObject.NULL -> null
            is JSONObject -> Base64.decode(v.getString("base64"), Base64.NO_WRAP)
            is Int -> v.toLong()
            else -> v
        }

        /** Live entries and accounts in a backup, for the confirmation before restoring. */
        internal fun summarise(content: JSONObject): BackupSummary {
            val tables = content.getJSONObject("tables")
            fun live(table: String): Int {
                val t = tables.optJSONObject(table) ?: return 0
                val columns = t.getJSONArray("columns")
                val deleted = (0 until columns.length()).firstOrNull { columns.getString(it) == "is_deleted" }
                val rows = t.getJSONArray("rows")
                return (0 until rows.length()).count { i -> deleted == null || rows.getJSONArray(i).optLong(deleted) == 0L }
            }
            return BackupSummary(content.getLong("created_at"), content.getInt("database_version"), live("transactions"), live("accounts"))
        }
    }
}
