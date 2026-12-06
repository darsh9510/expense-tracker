package com.darsh.expensetracker.feature.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.core.database.sync.CloudTables
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.CloudRest
import com.darsh.expensetracker.feature.sync.data.LocalTables
import com.darsh.expensetracker.feature.sync.data.SupabaseAuth
import com.darsh.expensetracker.feature.sync.data.SyncEngine
import com.darsh.expensetracker.feature.sync.domain.SyncResult
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 7.5: everything entered before signing in goes to the cloud. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class FirstUploadTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private val cloud = FakeSupabase()
    private val config = CloudConfig("https://x.supabase.co", "sb_publishable_test", "web")
    private lateinit var engine: SyncEngine
    private val me = "22222222-2222-2222-2222-222222222222"

    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        // A year of use before v0.7: 1,200 entries, all owned by "local".
        db.accountDao().upsert(
            AccountEntity(
                id = "hdfc", createdAt = 1, updatedAt = 1, name = "HDFC", type = "BANK", icon = "Bank", color = "#2E7D32",
                openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
        repeat(1_200) { i ->
            db.transactionDao().upsert(
                TransactionEntity(
                    id = "e$i", createdAt = 1, updatedAt = 1, type = "EXPENSE", amountPaise = 100L + i, mySharePaise = 100L + i,
                    date = "2026-06-01", time = null, accountId = "hdfc", toAccountId = null, categoryId = null, subcategoryId = null,
                    note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
                    subscriptionId = null, incomeSourceId = null, sipId = null,
                ),
            )
        }
        // Then you sign in.
        settings.set(Key.CloudUserId, me)
        settings.set(Key.CloudAccessToken, "access")
        settings.set(Key.CloudRefreshToken, "refresh")
        settings.set(Key.CloudExpiresAt, Long.MAX_VALUE.toString())
        settings.set(Key.DataOwnerId, me)
        val auth = AuthRepository(config, SupabaseAuth(config, cloud), settings)
        engine = SyncEngine(config, auth, LocalTables(db), CloudRest(config, cloud), settings)
    }

    @After fun close() = db.close()

    private fun count(sql: String): Int = db.openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getInt(0) }

    @Test fun everythingGoesUpAndBecomesYours() = runTest {
        val result = engine.run()
        assertTrue("sync gave $result", result is SyncResult.Done)
        CloudTables.SYNC_ORDER.forEach { t ->
            // This phone's own settings (like "last synced at") never go up, so their owner doesn't matter.
            val phoneOnly = if (t == "settings") " AND scope != 'DEVICE'" else ""
            assertEquals("$t still has local rows", 0, count("SELECT COUNT(*) FROM `$t` WHERE user_id = 'local'$phoneOnly"))
        }
        assertEquals(0, count("SELECT COUNT(*) FROM transactions WHERE sync_status != 'SYNCED'"))
        assertEquals(1_200, cloud.rows("transactions").size)
        assertEquals(1, cloud.rows("accounts").size)
        assertEquals(emptyList<String>(), cloud.rows("transactions").map { it.getString("user_id") }.filter { it != me }.distinct())
    }

    @Test fun anInterruptedFirstUploadFinishesNextTimeWithoutDuplicates() = runTest {
        cloud.uploadsBeforeOffline = 2 // the accounts batch and one batch of 500 entries, then the connection drops
        assertEquals(SyncResult.Offline, engine.run())
        assertEquals(500, cloud.rows("transactions").size)
        assertEquals(700, count("SELECT COUNT(*) FROM transactions WHERE sync_status = 'PENDING'"))

        cloud.uploadsBeforeOffline = null
        assertTrue(engine.run() is SyncResult.Done)
        assertEquals(1_200, cloud.rows("transactions").size)
        assertEquals(0, count("SELECT COUNT(*) FROM transactions WHERE sync_status = 'PENDING'"))
    }
}
