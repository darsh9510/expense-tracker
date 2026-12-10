package com.darsh.expensetracker.core.database

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.security.SecureRandom

/**
 * Runs on a real Android phone (an emulator on GitHub Actions), with the real SQLCipher (issue 76).
 * Makes a database the way v0.1 to v0.9 did, with the stretched password, moves it to the direct key,
 * and checks that every row, the search index and the version came across. It also times how long
 * one connection takes to unlock with each kind of key, printed as "KeyTiming" in the build log.
 */
@RunWith(AndroidJUnit4::class)
class DirectKeyOnDeviceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val name = "direct-key-test.db"
    private val password = ByteArray(32).also { SecureRandom().nextBytes(it) }

    @Before fun setUp() {
        System.loadLibrary("sqlcipher")
        clean()
    }

    @After fun clean() {
        listOf(name, "$name-directkey", "$name-old").forEach { context.deleteDatabase(it) }
    }

    private fun open(key: ByteArray): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, name)
            .openHelperFactory(SupportOpenHelperFactory(key))
            .addMigrations(*Migrations.ALL)
            .build()

    private fun AppDatabase.count(sql: String): Long =
        openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getLong(0) }

    @Test
    fun movesAnOldDatabaseToTheDirectKeyWithEverythingInIt() {
        // An old-style database with 500 entries, as the phone has it today.
        open(password).apply {
            val db = openHelper.writableDatabase
            db.beginTransaction()
            try {
                repeat(500) { i ->
                    db.execSQL(
                        "INSERT INTO transactions (id, user_id, created_at, updated_at, is_deleted, sync_status, type, amount_paise, my_share_paise, date, note) " +
                            "VALUES (?, 'local', 0, 0, 0, 'PENDING', 'EXPENSE', ?, ?, '2026-12-01', ?)",
                        arrayOf<Any>("t$i", 100L * i, 100L * i, if (i % 10 == 0) "coffee with Rahul $i" else "lunch $i"),
                    )
                }
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
            close()
        }

        val files = SqlCipherFiles(context)
        val passwordMs = timeOpen(files, password)

        val upgrade = DatabaseKeyUpgrade(files)
        val key = upgrade.keyFor(name, password)
        assertEquals("moved to direct key", upgrade.outcome)

        val directMs = timeOpen(files, key)
        Log.i("KeyTiming", "one connection: stretched password $passwordMs ms, direct key $directMs ms")
        println("KeyTiming: one connection: stretched password $passwordMs ms, direct key $directMs ms")

        open(key).apply {
            assertEquals(500L, count("SELECT count(*) FROM transactions"))
            assertEquals(50L, count("SELECT count(*) FROM transactions_fts WHERE transactions_fts MATCH 'coffee'"))
            assertEquals(AppDatabase.VERSION, openHelper.readableDatabase.version)
            close()
        }
        // The old password no longer opens it, and the next start finds it already moved.
        assertTrue(!files.opens(name, password))
        assertEquals(key.toList(), upgrade.keyFor(name, password).toList())
        assertEquals("direct key", upgrade.outcome)
        assertTrue(directMs < passwordMs)
    }

    @Test
    fun aFreshInstallStartsWithTheDirectKey() {
        val upgrade = DatabaseKeyUpgrade(SqlCipherFiles(context))
        val key = upgrade.keyFor(name, password)
        assertEquals("new, direct key", upgrade.outcome)
        open(key).apply {
            assertEquals(0L, count("SELECT count(*) FROM transactions"))
            close()
        }
    }

    private fun timeOpen(files: SqlCipherFiles, key: ByteArray): Long {
        val start = System.nanoTime()
        assertTrue(files.opens(name, key))
        return (System.nanoTime() - start) / 1_000_000
    }
}
