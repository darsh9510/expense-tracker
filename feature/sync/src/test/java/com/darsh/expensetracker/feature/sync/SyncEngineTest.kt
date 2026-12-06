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
import com.darsh.expensetracker.core.database.entity.PersonEntity
import com.darsh.expensetracker.core.database.entity.SyncTombstoneEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.CloudRest
import com.darsh.expensetracker.feature.sync.data.LocalTables
import com.darsh.expensetracker.feature.sync.data.SupabaseAuth
import com.darsh.expensetracker.feature.sync.data.SyncEngine
import com.darsh.expensetracker.feature.sync.domain.SyncResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 7.4 checks with a real phone database and a pretend cloud. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SyncEngineTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsStore
    private val cloud = FakeSupabase()
    private val config = CloudConfig("https://x.supabase.co", "sb_publishable_test", "web")
    private lateinit var engine: SyncEngine
    private val me = "11111111-1111-1111-1111-111111111111"

    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        // Signed in, with an access token that is good for a long time.
        settings.set(Key.CloudUserId, me)
        settings.set(Key.CloudEmail, "d@example.com")
        settings.set(Key.CloudAccessToken, "access")
        settings.set(Key.CloudRefreshToken, "refresh")
        settings.set(Key.CloudExpiresAt, Long.MAX_VALUE.toString())
        settings.set(Key.DataOwnerId, me)
        val auth = AuthRepository(config, SupabaseAuth(config, cloud), settings)
        engine = SyncEngine(config, auth, LocalTables(db), CloudRest(config, cloud), settings)
    }

    @After fun close() = db.close()

    private fun account(id: String, name: String, updatedAt: Long = 10) = AccountEntity(
        id = id, createdAt = 1, updatedAt = updatedAt, name = name, type = "BANK", icon = "Bank", color = "#2E7D32",
        openingBalancePaise = 1_000_00, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
    )

    private fun entry(id: String, paise: Long, note: String?, updatedAt: Long = 10) = TransactionEntity(
        id = id, createdAt = 1, updatedAt = updatedAt, type = "EXPENSE", amountPaise = paise, mySharePaise = paise, date = "2026-12-06",
        time = null, accountId = "hdfc", toAccountId = null, categoryId = null, subcategoryId = null, note = note,
        direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
        subscriptionId = null, incomeSourceId = null, sipId = null,
    )

    private fun status(table: String, id: String): String? =
        db.openHelper.readableDatabase.query("SELECT sync_status FROM `$table` WHERE id = ?", arrayOf(id)).use { if (it.moveToFirst()) it.getString(0) else null }

    private fun count(sql: String): Int = db.openHelper.readableDatabase.query(sql).use { it.moveToFirst(); it.getInt(0) }

    @Test fun dataEnteredOfflineUploadsWhenBackOnline() = runTest {
        db.accountDao().upsert(account("hdfc", "HDFC"))
        db.transactionDao().upsert(entry("e1", 450_00, "DMart"))
        cloud.offline = true
        assertEquals(SyncResult.Offline, engine.run())
        assertEquals("PENDING", status("transactions", "e1"))
        assertEquals("You're offline", settings.getString(Key.SyncLastError))

        cloud.offline = false
        val result = engine.run { 5_000 }
        assertTrue(result is SyncResult.Done)
        assertEquals("SYNCED", status("transactions", "e1"))
        assertEquals("SYNCED", status("accounts", "hdfc"))
        val up = cloud.row("transactions", "e1")!!
        assertEquals(me, up.getString("user_id"))
        assertEquals(450_00L, up.getLong("amount_paise"))
        assertFalse(up.has("sync_status"))
        assertEquals("5000", settings.getString(Key.SyncLastOkAt))
        assertEquals("", settings.getString(Key.SyncLastError))
    }

    @Test fun theLaterEditWinsEitherWay() = runTest {
        db.accountDao().upsert(account("hdfc", "HDFC"))
        db.transactionDao().upsert(entry("e1", 100_00, "phone", updatedAt = 100))
        db.transactionDao().upsert(entry("e2", 100_00, "phone", updatedAt = 300))
        cloud.put("transactions", JSONObject(cloudEntry("e1", 200_00, "cloud", 200)))
        cloud.put("transactions", JSONObject(cloudEntry("e2", 200_00, "cloud", 200)))
        engine.run()
        // e1 was edited later in the cloud: the cloud's edit comes down.
        assertEquals("cloud", db.transactionDao().get("e1")!!.note)
        assertEquals("SYNCED", status("transactions", "e1"))
        // e2 was edited later on the phone: the phone's edit goes up and stays.
        assertEquals("phone", db.transactionDao().get("e2")!!.note)
        assertEquals("phone", cloud.row("transactions", "e2")!!.getString("note"))
    }

    @Test fun aRowChangedDuringItsUploadStaysPending() = runTest {
        db.accountDao().upsert(account("hdfc", "HDFC"))
        cloud.duringUpload = {
            cloud.duringUpload = null
            runBlocking { db.accountDao().upsert(account("hdfc", "HDFC Salary", updatedAt = 20)) }
        }
        engine.run()
        assertEquals("PENDING", status("accounts", "hdfc"))
        engine.run()
        assertEquals("SYNCED", status("accounts", "hdfc"))
        assertEquals("HDFC Salary", cloud.row("accounts", "hdfc")!!.getString("name"))
    }

    @Test fun aPermanentDeleteRemovesTheCloudRowAndItDoesNotComeBack() = runTest {
        db.accountDao().upsert(account("hdfc", "HDFC"))
        db.transactionDao().upsert(entry("e1", 100_00, null))
        engine.run()
        assertTrue(cloud.row("transactions", "e1") != null)
        db.transactionDao().deleteForGood("e1")
        db.historyDao().insertTombstone(SyncTombstoneEntity("transactions", "e1", 50))
        engine.run()
        assertNull(cloud.row("transactions", "e1"))
        assertEquals(0, count("SELECT COUNT(*) FROM sync_tombstones"))
        engine.run()
        assertNull(db.transactionDao().get("e1"))
    }

    @Test fun aDownloadedEntryShowsInSearchAndInItsBalance() = runTest {
        db.accountDao().upsert(account("hdfc", "HDFC"))
        engine.run()
        cloud.put("transactions", JSONObject(cloudEntry("e9", 250_00, "Croma headphones", 50)))
        val result = engine.run() as SyncResult.Done
        assertEquals(1, result.downloaded)
        assertEquals("SYNCED", status("transactions", "e9"))
        assertEquals(1, count("SELECT COUNT(*) FROM transactions_fts WHERE transactions_fts MATCH 'croma*'"))
        val hdfc = db.accountDao().observeWithBalances().first().single { it.id == "hdfc" }
        assertEquals(1_000_00L - 250_00L, hdfc.balancePaise)
    }

    @Test fun thisPhonesSettingsAndContactLinksNeverGoUp() = runTest {
        settings.set(Key.DevShowUnfinished, "true")
        db.personDao().upsert(PersonEntity(id = "p1", createdAt = 1, updatedAt = 1, name = "Rahul", phone = null, contactKey = "content://contacts/7", note = null, isArchived = false))
        engine.run()
        assertTrue(cloud.rows("settings").isEmpty())
        val rahul = cloud.row("people", "p1")!!
        assertFalse(rahul.has("contact_key"))
        assertEquals(0, engine.observePendingCount().first())
    }

    @Test fun aSettingFromTheCloudReplacesAnOlderOneWithTheSameName() = runTest {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("INSERT INTO settings (id, user_id, created_at, updated_at, is_deleted, sync_status, `key`, value, scope) VALUES ('mine', 'local', 1, 5, 0, 'SYNCED', 'daily_reminder_time', '21:00', 'SYNCED')")
        cloud.put("settings", JSONObject("""{"id":"theirs","user_id":"$me","created_at":1,"updated_at":9,"is_deleted":0,"deleted_at":null,"key":"daily_reminder_time","value":"22:30","scope":"SYNCED"}"""))
        engine.run()
        assertEquals(1, count("SELECT COUNT(*) FROM settings WHERE `key` = 'daily_reminder_time'"))
        assertEquals("theirs", db.openHelper.readableDatabase.query("SELECT id FROM settings WHERE `key` = 'daily_reminder_time'").use { it.moveToFirst(); it.getString(0) })
    }

    @Test fun signedOutDoesNothing() = runTest {
        settings.set(Key.CloudRefreshToken, "")
        db.accountDao().upsert(account("hdfc", "HDFC"))
        assertEquals(SyncResult.SignedOut, engine.run())
        assertTrue(cloud.tables.isEmpty())
    }

    private fun cloudEntry(id: String, paise: Long, note: String, updatedAt: Long) = """
        {"id":"$id","user_id":"$me","created_at":1,"updated_at":$updatedAt,"is_deleted":0,"deleted_at":null,
         "type":"EXPENSE","amount_paise":$paise,"my_share_paise":$paise,"date":"2026-12-06","time":null,"account_id":"hdfc",
         "to_account_id":null,"category_id":null,"subcategory_id":null,"note":"$note","direction":null,"person_id":null,
         "paid_by_person_id":null,"refund_of_id":null,"recurring_rule_id":null,"subscription_id":null,"income_source_id":null,"sip_id":null}
    """.trimIndent()
}
