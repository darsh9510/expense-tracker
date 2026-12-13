package com.darsh.expensetracker.core.database.testdata

import android.database.Cursor
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Spec 10.3: puts rows into every table of the database, whatever tables there are, so a round trip through a
 * backup file or the cloud can be checked table by table. A table added later gets rows too, so it can't be
 * forgotten. Odd values on purpose: emoji characters and line breaks in text, ₹0 and very large amounts, deleted rows.
 * Used by tests and the debug test database only, never the real one.
 */
object EveryTable {

    /** What the helpers need from a database, so a Room database and a plain old-version file both work. */
    class Sql(val query: (String) -> Cursor, val exec: (String, Array<Any?>) -> Unit, val inTransaction: (() -> Unit) -> Unit)

    private fun SupportSQLiteDatabase.sql() = Sql(
        { q -> query(q) },
        { q, args -> execSQL(q, args) },
        { work -> beginTransaction(); try { work(); setTransactionSuccessful() } finally { endTransaction() } },
    )

    /** For a database file made by an older app version, opened without Room. */
    fun of(db: android.database.sqlite.SQLiteDatabase) = Sql(
        { q -> db.rawQuery(q, null) },
        { q, args -> db.execSQL(q, args) },
        { work -> db.beginTransaction(); try { work(); db.setTransactionSuccessful() } finally { db.endTransaction() } },
    )

    /** Every table the app keeps, without SQLite's and Room's own and the search index. */
    fun tables(db: SupportSQLiteDatabase): List<String> = tables(db.sql())

    fun tables(db: Sql): List<String> =
        db.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'transactions_fts%' " +
                "AND name NOT IN ('android_metadata', 'room_master_table') ORDER BY name",
        ).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    private data class Column(val name: String, val type: String, val notNull: Boolean, val primaryKey: Boolean)

    private fun columns(db: Sql, table: String): List<Column> =
        db.query("PRAGMA table_info(`$table`)").use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Column(
                            c.getString(c.getColumnIndexOrThrow("name")), c.getString(c.getColumnIndexOrThrow("type")).uppercase(),
                            c.getInt(c.getColumnIndexOrThrow("notnull")) == 1, c.getInt(c.getColumnIndexOrThrow("pk")) > 0,
                        ),
                    )
                }
            }
        }

    /** Adds [rows] rows to every table (skipping [skip]), with [ownerId] as the owner. Returns how many tables. */
    fun fill(db: SupportSQLiteDatabase, rows: Int = 3, ownerId: String = "local", skip: Set<String> = emptySet()): Int =
        fill(db.sql(), rows, ownerId, skip)

    fun fill(db: Sql, rows: Int = 3, ownerId: String = "local", skip: Set<String> = emptySet()): Int {
        val tables = tables(db).filter { it !in skip }
        db.exec("PRAGMA foreign_keys = OFF", emptyArray())
        db.inTransaction {
            for (table in tables) {
                val cols = columns(db, table)
                for (n in 1..rows) {
                    val values = cols.map { valueFor(table, it, n, ownerId) }
                    db.exec(
                        "INSERT OR IGNORE INTO `$table` (" + cols.joinToString { "`${it.name}`" } + ") VALUES (" + cols.joinToString { "?" } + ")",
                        values.toTypedArray(),
                    )
                }
            }
        }
        return tables.size
    }

    private fun valueFor(table: String, c: Column, n: Int, ownerId: String): Any? = when {
        c.name == "user_id" -> ownerId
        c.name == "sync_status" -> "PENDING"
        c.name == "is_deleted" -> if (n == rows3) 1L else 0L
        c.name == "deleted_at" -> if (n == rows3) 9_000L + n else null
        c.name == "created_at" || c.name == "updated_at" -> 1_000L + n
        c.name.endsWith("_paise") -> when (n) { 1 -> 0L; 2 -> 99_99_99_99_999L; else -> -12_345L }
        c.name.endsWith("_date") || c.name == "date" -> "2026-12-0$n"
        c.name == "month" -> "2026-1$n".take(7)
        c.name == "effective_from" -> "2026-0$n"
        c.name == "alert_points" -> listOf("80,100", "", "50,75,90")[n - 1]
        c.name == "carry_over" -> listOf(1L, 0L, 1L)[n - 1]
        c.type.contains("INT") -> n.toLong() + (if (c.primaryKey) 0 else 10)
        c.type.contains("REAL") -> n * 1.5
        c.type.contains("BLOB") -> byteArrayOf(n.toByte(), 0, -1)
        c.primaryKey || c.name == "id" || c.name == "key" -> "${table}_$n"
        c.name.endsWith("_id") -> "${c.name}_$n"
        else -> listOf("Plain $n", "Note with emoji \uD83C\uDF5B and a\nline break $n", "Quotes ' \" and ₹ $n")[(n - 1) % 3]
    }

    private const val rows3 = 3

    /**
     * Every row of every table as text, sorted, so two databases can be compared. [skipColumns] (by table, or "*"
     * for every table) and [skipTables] are left out.
     */
    fun snapshot(
        db: SupportSQLiteDatabase,
        skipTables: Set<String> = emptySet(),
        skipColumns: Map<String, Set<String>> = emptyMap(),
        rowFilter: (table: String, row: Map<String, String?>) -> Boolean = { _, _ -> true },
    ): Map<String, List<String>> = snapshot(db.sql(), skipTables, skipColumns, rowFilter)

    fun snapshot(
        db: Sql,
        skipTables: Set<String> = emptySet(),
        skipColumns: Map<String, Set<String>> = emptyMap(),
        rowFilter: (table: String, row: Map<String, String?>) -> Boolean = { _, _ -> true },
    ): Map<String, List<String>> =
        tables(db).filter { it !in skipTables }.associateWith { table ->
            val skip = skipColumns["*"].orEmpty() + skipColumns[table].orEmpty()
            db.query("SELECT * FROM `$table`").use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val row = (0 until c.columnCount).filter { c.getColumnName(it) !in skip }
                            .associate { c.getColumnName(it) to text(c, it) }
                        if (rowFilter(table, row)) add(row.entries.sortedBy { it.key }.joinToString("|") { "${it.key}=${it.value}" })
                    }
                }.sorted()
            }
        }

    private fun text(c: Cursor, i: Int): String? = when (c.getType(i)) {
        Cursor.FIELD_TYPE_NULL -> null
        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i).toString()
        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i).toString()
        Cursor.FIELD_TYPE_BLOB -> c.getBlob(i).joinToString(",")
        else -> c.getString(i)
    }
}
