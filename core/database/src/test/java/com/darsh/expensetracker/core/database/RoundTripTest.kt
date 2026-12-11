package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.BackupCrypto
import com.darsh.expensetracker.core.database.backup.DatabaseBackup
import com.darsh.expensetracker.core.database.testdata.EveryTable
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/** Spec 10.3: every table comes back from a backup file exactly as it was. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RoundTripTest {
    private lateinit var context: Context
    private lateinit var phone: AppDatabase
    private lateinit var newPhone: AppDatabase
    private val password = "monsoon-2026".toCharArray()

    @Before fun open() {
        context = ApplicationProvider.getApplicationContext()
        phone = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        newPhone = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun close() {
        phone.close()
        newPhone.close()
    }

    private fun backupOf(db: AppDatabase, name: String) =
        DatabaseBackup(db, File(context.filesDir, "$name-safety.etbak").also { it.delete() }, { "phone-key".toCharArray() }, rounds = 1_000)

    /** A restore marks every row as changed now (spec 7.3) and empties the sync bookkeeping: the only expected differences. */
    private val changedByRestore = mapOf("*" to setOf("sync_status", "updated_at"))
    private val emptiedByRestore = setOf("sync_state")

    @Test fun everyTableRoundTripsThroughABackupFile() {
        val sql = phone.openHelper.writableDatabase
        val tables = EveryTable.tables(sql)
        assertEquals(tables.size, EveryTable.fill(sql))
        val before = EveryTable.snapshot(sql, emptiedByRestore, changedByRestore)
        // Every table really has rows, so none can be skipped by accident.
        before.forEach { (table, rows) -> assertTrue("$table has no rows to check", rows.isNotEmpty()) }

        val file = backupOf(phone, "a").create(password)
        val restore = backupOf(newPhone, "b")
        restore.restore(restore.open(file, password), now = 12_345)

        val after = EveryTable.snapshot(newPhone.openHelper.writableDatabase, emptiedByRestore, changedByRestore)
        assertEquals("Tables", before.keys, after.keys)
        tables.filter { it !in emptiedByRestore }.forEach { t -> assertEquals("Rows of $t", before[t], after[t]) }
    }

    /** Spec 10.3: a backup made by every older database version still restores, every row of it. */
    @Test fun aBackupFromEveryOlderVersionRestores() {
        for (version in 1 until AppDatabase.VERSION) {
            val old = context.getDatabasePath("backup_old_v$version.db").also { it.parentFile?.mkdirs(); it.delete() }
            MigrationTest.createFromSchema(old, version)
            val (counts, json) = SQLiteDatabase.openDatabase(old.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val sql = EveryTable.of(db)
                EveryTable.fill(sql)
                val counts = EveryTable.tables(sql).associateWith { t -> count(sql.query, t) }
                counts to DatabaseBackup.dump(version, 1) { q -> db.rawQuery(q, null) }
            }

            val target = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
            val restore = backupOf(target, "old$version")
            val opened = restore.open(BackupCrypto.encrypt(json.toString().toByteArray(), password, rounds = 1_000), password)
            assertEquals(version, opened.summary.databaseVersion)
            restore.restore(opened)
            val sql = target.openHelper.readableDatabase
            counts.filterKeys { it !in emptiedByRestore }.forEach { (t, n) ->
                assertTrue("$t had no rows in version $version", n > 0)
                assertEquals("Rows of $t restored from version $version", n, count({ q -> sql.query(q) }, t))
            }
            target.close()
        }
    }

    private fun count(query: (String) -> android.database.Cursor, table: String): Int =
        query("SELECT COUNT(*) FROM `$table`").use { c -> c.moveToFirst(); c.getInt(0) }
}
