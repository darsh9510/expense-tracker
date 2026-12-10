package com.darsh.expensetracker.core.database

import android.content.Context
import net.zetetic.database.DatabaseErrorHandler
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File

/** The real file work for [DatabaseKeyUpgrade], using SQLCipher directly (before Room opens anything). */
internal class SqlCipherFiles(private val context: Context) : DatabaseKeyUpgrade.Files {
    private fun file(name: String): File = context.getDatabasePath(name)
    private val suffixes = listOf("", "-wal", "-shm", "-journal")

    override fun exists(name: String) = file(name).exists()

    override fun rename(from: String, to: String) {
        delete(to)
        suffixes.forEach { s ->
            val f = File(file(from).path + s)
            if (f.exists() && !f.renameTo(File(file(to).path + s))) error("couldn't rename ${f.name}")
        }
    }

    override fun delete(name: String) {
        suffixes.forEach { s -> File(file(name).path + s).delete() }
    }

    private fun <T> open(name: String, key: ByteArray, block: (SQLiteDatabase) -> T): T {
        // Never null here: SQLCipher's default handler deletes a file it can't read, and a wrong key looks unreadable.
        val db = SQLiteDatabase.openDatabase(file(name).path, key, null, SQLiteDatabase.OPEN_READWRITE, KEEP_FILE, null)
        try { return block(db) } finally { db.close() }
    }

    override fun opens(name: String, key: ByteArray): Boolean = runCatching {
        open(name, key) { db -> db.rawQuery("SELECT count(*) FROM sqlite_master", null).use { it.moveToFirst() } }
    }.getOrDefault(false)

    override fun copy(from: String, fromKey: ByteArray, to: String, toKey: ByteArray) {
        val version = open(from, fromKey) { db ->
            // Write everything waiting in the WAL file into the database first.
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            val v = db.version
            val path = file(to).path.replace("'", "''")
            db.rawExecSQL("ATTACH DATABASE '$path' AS directkey KEY \"${String(toKey, Charsets.US_ASCII)}\"")
            db.rawExecSQL("SELECT sqlcipher_export('directkey')")
            db.rawExecSQL("DETACH DATABASE directkey")
            v
        }
        // The version is set by opening the copy itself: a PRAGMA on the attached copy can run on another
        // connection that never saw the ATTACH, which made every move fail on phones (found by the emulator test).
        open(to, toKey) { it.version = version }
    }

    override fun same(a: String, aKey: ByteArray, b: String, bKey: ByteArray): Boolean =
        open(a, aKey) { summary(it) } == open(b, bKey) { summary(it) }

    /** The version plus every table with its row count. */
    private fun summary(db: SQLiteDatabase): List<String> {
        val tables = db.rawQuery("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%' ORDER BY name", null)
            .use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        return listOf("version ${db.version}") + tables.map { t ->
            t + " " + db.rawQuery("SELECT count(*) FROM `$t`", null).use { it.moveToFirst(); it.getLong(0) }
        }
    }

    private companion object {
        /** Does nothing: a file that won't open is left exactly as it is. */
        val KEEP_FILE = DatabaseErrorHandler { _, _ -> }
    }
}
