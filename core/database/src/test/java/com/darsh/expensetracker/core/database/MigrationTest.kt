package com.darsh.expensetracker.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

/**
 * Migration safety (PLAN.md v0.1 feature 1.14).
 *
 * 1. The layout of every database version is saved in core/database/schemas/ (committed to Git).
 * 2. A database made with every OLD layout upgrades to the newest version through Migrations.ALL,
 *    and Room confirms the result matches the newest layout exactly. A missing or wrong
 *    migration fails this test, so it can never reach the phone.
 * 3. The data-wiping fallback is never used anywhere in the code.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class MigrationTest {

    @Test
    fun everyVersionHasASavedSchema() {
        for (version in 1..AppDatabase.VERSION) {
            assertTrue("Missing schema file for version $version", File(schemaDir, "$version.json").exists())
        }
    }

    @Test
    fun everyOldVersionUpgradesToTheNewest() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (version in 1 until AppDatabase.VERSION) {
            val file = context.getDatabasePath("migration_test_v$version.db")
            file.parentFile?.mkdirs()
            file.delete()
            createFromSchema(file, version)
            val db = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
                .addMigrations(*Migrations.ALL)
                .allowMainThreadQueries()
                .build()
            // Opening runs the migrations, then Room checks every table against the newest layout.
            db.openHelper.writableDatabase.query("SELECT 1").close()
            db.close()
        }
    }

    /** Spec 2.12: upgrading from version 1 to 2 keeps every entry, and the search index covers the old ones. */
    @Test
    fun upgradingFrom1To2KeepsEveryEntryAndIndexesTheirNotes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration_1_2_data.db")
        file.parentFile?.mkdirs()
        file.delete()
        createFromSchema(file, 1)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
            for ((id, note) in listOf("a" to "DMart groceries", "b" to "Auto to office", "c" to null)) {
                old.execSQL(
                    "INSERT INTO transactions (id, user_id, created_at, updated_at, is_deleted, sync_status, type, " +
                        "amount_paise, my_share_paise, date, note) VALUES (?, 'local', 1, 1, 0, 'PENDING', 'EXPENSE', 100, 100, '2026-10-01', ?)",
                    arrayOf(id, note),
                )
            }
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        val sql = db.openHelper.writableDatabase
        sql.query("SELECT COUNT(*) FROM transactions").use { c -> c.moveToFirst(); assertEquals(3, c.getInt(0)) }
        sql.query(
            "SELECT t.id FROM transactions t WHERE t.rowid IN (SELECT docid FROM transactions_fts WHERE transactions_fts MATCH 'dmart*')",
        ).use { c -> c.moveToFirst(); assertEquals("a", c.getString(0)); assertEquals(1, c.count) }
        db.close()
    }

    /** Spec 10.6: upgrading from version 3 to 4 keeps every budget, each warning at 80% and 100%. */
    @Test
    fun upgradingFrom3To4KeepsBudgetsWithEightyAndHundred() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration_3_4_data.db")
        file.parentFile?.mkdirs()
        file.delete()
        createFromSchema(file, 3)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
            old.execSQL(
                "INSERT INTO budgets (id, user_id, created_at, updated_at, is_deleted, sync_status, category_id, amount_paise, effective_from) " +
                    "VALUES ('b1', 'local', 1, 1, 0, 'SYNCED', 'cat_food', 600000, '2026-12')",
            )
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        db.openHelper.writableDatabase.query("SELECT amount_paise, alert_points FROM budgets WHERE id = 'b1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(600000L, c.getLong(0))
            assertEquals("80,100", c.getString(1))
        }
        db.close()
    }

    /** Spec 14.2: upgrading from version 4 to 5 keeps every budget, with carry-over off. */
    @Test
    fun upgradingFrom4To5KeepsBudgetsWithCarryOverOff() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration_4_5_data.db")
        file.parentFile?.mkdirs()
        file.delete()
        createFromSchema(file, 4)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
            old.execSQL(
                "INSERT INTO budgets (id, user_id, created_at, updated_at, is_deleted, sync_status, category_id, amount_paise, effective_from, alert_points) " +
                    "VALUES ('b1', 'local', 1, 1, 0, 'SYNCED', 'cat_food', 500000, '2026-12', '50,100')",
            )
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        db.openHelper.writableDatabase.query("SELECT amount_paise, alert_points, carry_over FROM budgets WHERE id = 'b1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(500000L, c.getLong(0))
            assertEquals("50,100", c.getString(1))
            assertEquals(0L, c.getLong(2))
        }
        db.close()
    }

    /** Spec 6.5: upgrading from version 2 to 3 keeps every fund, with no investment account set yet. */
    @Test
    fun upgradingFrom2To3KeepsFundsAndAddsTheirAccount() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("migration_2_3_data.db")
        file.parentFile?.mkdirs()
        file.delete()
        createFromSchema(file, 2)
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { old ->
            old.execSQL(
                "INSERT INTO funds (id, user_id, created_at, updated_at, is_deleted, sync_status, amfi_code, name, is_elss) " +
                    "VALUES ('f1', 'local', 1, 1, 0, 'PENDING', '120716', 'UTI Nifty 50 Index Fund', 0)",
            )
        }
        val db = Room.databaseBuilder(context, AppDatabase::class.java, file.absolutePath)
            .addMigrations(*Migrations.ALL)
            .allowMainThreadQueries()
            .build()
        db.openHelper.writableDatabase.query("SELECT name, account_id FROM funds WHERE id = 'f1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("UTI Nifty 50 Index Fund", c.getString(0))
            assertTrue(c.isNull(1))
        }
        db.close()
    }

    @Test
    fun theDataWipingFallbackIsNeverUsed() {
        val offenders = File("src/main").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { f -> f.readLines().any { line -> !line.trim().startsWith("//") && "fallbackToDestructiveMigration" in line } }
            .toList()
        assertTrue("fallbackToDestructiveMigration used in $offenders", offenders.isEmpty())
    }

    companion object {
        private val schemaDir = File("schemas/${AppDatabase::class.java.name}")

        /** Builds a database file exactly as an old app version would have, from its saved schema. */
        fun createFromSchema(file: File, version: Int) {
            val json = JSONObject(File(schemaDir, "$version.json").readText()).getJSONObject("database")
            val sqlite = SQLiteDatabase.openOrCreateDatabase(file, null)
            val entities = json.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                sqlite.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    sqlite.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = json.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) sqlite.execSQL(setup.getString(i))
            sqlite.version = version
            sqlite.close()
        }
    }
}
