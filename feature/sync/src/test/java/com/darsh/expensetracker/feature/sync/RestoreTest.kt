package com.darsh.expensetracker.feature.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.core.database.entity.CategoryEntity
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.CloudRest
import com.darsh.expensetracker.feature.sync.data.LocalTables
import com.darsh.expensetracker.feature.sync.data.SupabaseAuth
import com.darsh.expensetracker.feature.sync.data.SyncEngine
import com.darsh.expensetracker.feature.sync.domain.RestoreResult
import com.darsh.expensetracker.feature.sync.domain.SyncResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 7.6: a fresh install gets everything back from the cloud. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RestoreTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private val cloud = FakeSupabase()
    private val config = CloudConfig("https://x.supabase.co", "sb_publishable_test", "web")
    private lateinit var engine: SyncEngine
    private val me = "33333333-3333-3333-3333-333333333333"

    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        // What a fresh install makes by itself: the starter categories, never edited.
        db.categoryDao().upsert(category("cat_food", "Food", updatedAt = 0))
        db.categoryDao().upsert(category("cat_travel", "Travel", updatedAt = 0))
        settings.set(Key.CloudUserId, me)
        settings.set(Key.CloudAccessToken, "access")
        settings.set(Key.CloudRefreshToken, "refresh")
        settings.set(Key.CloudExpiresAt, Long.MAX_VALUE.toString())
        settings.set(Key.DataOwnerId, me)
        val auth = AuthRepository(config, SupabaseAuth(config, cloud), settings)
        engine = SyncEngine(config, auth, LocalTables(db), CloudRest(config, cloud), settings)
    }

    @After fun close() = db.close()

    private fun category(id: String, name: String, updatedAt: Long) = CategoryEntity(
        id = id, createdAt = 1, updatedAt = updatedAt, name = name, kind = "EXPENSE", parentId = null,
        icon = "Food", color = "#E53935", isArchived = false, sortOrder = 0,
    )

    private fun count(sql: String): Int = db.openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getInt(0) }

    /** Your old phone's data, already in the cloud: one account, 2,500 entries, and "Food" renamed to "Food and dining". */
    private fun oldPhoneInTheCloud() {
        cloud.put("accounts", JSONObject("""{"id":"hdfc","user_id":"$me","created_at":1,"updated_at":5,"is_deleted":0,"deleted_at":null,"name":"HDFC","type":"BANK","icon":"Bank","color":"#2E7D32","opening_balance_paise":50000000,"opening_date":"2026-01-01","include_in_net_worth":1,"is_archived":0,"sort_order":0}"""))
        cloud.put("categories", JSONObject("""{"id":"cat_food","user_id":"$me","created_at":1,"updated_at":7,"is_deleted":0,"deleted_at":null,"name":"Food and dining","kind":"EXPENSE","parent_id":null,"icon":"Food","color":"#E53935","is_archived":0,"sort_order":0}"""))
        repeat(2_500) { i ->
            cloud.put("transactions", JSONObject("""{"id":"e$i","user_id":"$me","created_at":1,"updated_at":9,"is_deleted":0,"deleted_at":null,"type":"EXPENSE","amount_paise":100,"my_share_paise":100,"date":"2026-11-01","time":null,"account_id":"hdfc","to_account_id":null,"category_id":"cat_food","subcategory_id":null,"note":null,"direction":null,"person_id":null,"paid_by_person_id":null,"refund_of_id":null,"recurring_rule_id":null,"subscription_id":null,"income_source_id":null,"sip_id":null}"""))
        }
    }

    @Test fun aFreshInstallRestoresEverything() = runTest {
        oldPhoneInTheCloud()
        val result = engine.restore()
        assertTrue(result is RestoreResult.Finished && result.sync is SyncResult.Done)
        assertEquals(2_500, count("SELECT COUNT(*) FROM transactions"))
        assertEquals(1, count("SELECT COUNT(*) FROM accounts"))
        // Your edit from the old phone wins over the fresh install's starter category.
        assertEquals("Food and dining", db.categoryDao().get("cat_food")!!.name)
        // Something the fresh install made that the cloud doesn't have is gone.
        assertEquals(0, count("SELECT COUNT(*) FROM categories WHERE id = 'cat_travel'"))
        val hdfc = db.accountDao().observeWithBalances().first().single()
        assertEquals(500_000_00L - 2_500 * 100L, hdfc.balancePaise)
        assertEquals(0, count("SELECT COUNT(*) FROM transactions WHERE sync_status != 'SYNCED'"))
    }

    @Test fun anInterruptedRestoreFinishesNextTimeWithoutDuplicates() = runTest {
        oldPhoneInTheCloud()
        cloud.downloadsBeforeOffline = 8 // settings, accounts, credit cards, categories, tags, people, events, one page of entries
        val first = engine.restore()
        assertEquals(RestoreResult.Finished(SyncResult.Offline), first)
        assertEquals(1_000, count("SELECT COUNT(*) FROM transactions"))

        cloud.downloadsBeforeOffline = null
        assertTrue(engine.run() is SyncResult.Done)
        assertEquals(2_500, count("SELECT COUNT(*) FROM transactions"))
    }

    @Test fun anEmptyCloudLeavesThePhoneAsItIs() = runTest {
        assertEquals(RestoreResult.NothingToRestore, engine.restore())
        assertEquals(2, count("SELECT COUNT(*) FROM categories"))
        assertFalse(engine.phoneHasOwnData())
    }
}
