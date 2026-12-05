package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.entity.SettingEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * Checks that the database has every table from docs/DATABASE.md. The full text search index
 * (`transactions_fts` and the helper tables SQLite makes for it, version 2) is left out: it is an
 * index over `transactions`, not a data table (decision D-14).
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DatabaseTablesTest {
    private lateinit var db: AppDatabase

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun close() = db.close()

    @Test
    fun everyTableFromDatabaseMdExists() {
        val expected = setOf(
            "accounts",
            "credit_cards",
            "categories",
            "tags",
            "transactions",
            "transaction_tags",
            "transaction_history",
            "recurring_rules",
            "templates",
            "people",
            "events",
            "splits",
            "split_shares",
            "ledger_entries",
            "subscriptions",
            "income_sources",
            "funds",
            "nav_history",
            "sips",
            "sip_versions",
            "sip_version_funds",
            "fund_transactions",
            "budgets",
            "budget_alerts",
            "savings_goals",
            "goal_contributions",
            "net_worth_snapshots",
            "ai_reports",
            "ai_chat_messages",
            "settings",
            "reminders",
            "sync_state",
            "sync_tombstones",
        )
        assertEquals("DATABASE.md lists 33 tables", 33, expected.size)
        val actual = mutableSetOf<String>()
        db.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'transactions_fts%' " +
                "AND name NOT IN ('room_master_table', 'android_metadata')",
        ).use { c -> while (c.moveToNext()) actual += c.getString(0) }
        assertEquals(expected, actual)
    }

    @Test
    fun everySyncedTableHasTheSharedColumns() {
        val shared = listOf("id", "user_id", "created_at", "updated_at", "is_deleted", "deleted_at", "sync_status")
        val phoneOnlyWithoutShared = setOf("sync_state", "sync_tombstones")
        val tables = mutableListOf<String>()
        db.openHelper.readableDatabase.query(
            "SELECT name FROM sqlite_master WHERE type = 'table' " +
                "AND name NOT LIKE 'sqlite_%' AND name NOT LIKE 'transactions_fts%' " +
                "AND name NOT IN ('room_master_table', 'android_metadata')",
        ).use { c -> while (c.moveToNext()) tables += c.getString(0) }
        for (table in tables - phoneOnlyWithoutShared) {
            val columns = mutableSetOf<String>()
            db.openHelper.readableDatabase.query("PRAGMA table_info(`$table`)").use { c ->
                while (c.moveToNext()) columns += c.getString(c.getColumnIndexOrThrow("name"))
            }
            for (col in shared) assertTrue("$table is missing shared column $col", col in columns)
        }
    }

    @Test
    fun theSearchIndexExists() {
        db.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE name = 'transactions_fts'").use { c ->
            assertTrue("transactions_fts is missing", c.moveToFirst())
        }
    }

    @Test
    fun settingsCanBeSavedAndReadBack() = runTest {
        val dao = db.settingsDao()
        assertNull(dao.get("app_lock_enabled"))
        dao.upsert(SettingEntity(id = "s1", createdAt = 1, updatedAt = 1, key = "app_lock_enabled", value = "true", scope = "DEVICE"))
        assertEquals("true", dao.get("app_lock_enabled")?.value)
        dao.upsert(SettingEntity(id = "s1", createdAt = 1, updatedAt = 2, key = "app_lock_enabled", value = "false", scope = "DEVICE"))
        assertEquals("false", dao.get("app_lock_enabled")?.value)
    }
}
