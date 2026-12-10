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
        // Write everything waiting in the WAL file into the database file first.
        open(from, fromKey) { db -> db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() } }
        delete(to)
        file(from).copyTo(file(to), overwrite = true)
        // Re-lock the copy with the direct key. Done on the copy itself, one connection, with no WAL:
        // an ATTACH + sqlcipher_export ran on different connections and failed on every phone
        // (found by the emulator test, issue 76).
        open(to, fromKey) { db ->
            db.disableWriteAheadLogging()
            db.changePassword(toKey)
        }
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
