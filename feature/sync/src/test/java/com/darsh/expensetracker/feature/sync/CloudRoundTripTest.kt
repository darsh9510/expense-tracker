package com.darsh.expensetracker.feature.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.core.database.sync.CloudTables
import com.darsh.expensetracker.core.database.testdata.EveryTable
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.CloudRest
import com.darsh.expensetracker.feature.sync.data.LocalTables
import com.darsh.expensetracker.feature.sync.data.SupabaseAuth
import com.darsh.expensetracker.feature.sync.data.SyncEngine
import com.darsh.expensetracker.feature.sync.domain.RestoreResult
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

/** Spec 10.3: every synced table goes up from one phone and comes back down on another exactly as it was. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CloudRoundTripTest {
    private val cloud = FakeSupabase()
    private val config = CloudConfig("https://x.supabase.co", "sb_publishable_test", "web")
    private val me = "44444444-4444-4444-4444-444444444444"
    private lateinit var phoneA: AppDatabase
    private lateinit var phoneB: AppDatabase

    private fun newPhone(): AppDatabase = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
        .allowMainThreadQueries().build()

    private suspend fun signedIn(db: AppDatabase): SyncEngine {
        val settings = SettingsStore(db.settingsDao())
        settings.set(Key.CloudUserId, me)
        settings.set(Key.CloudAccessToken, "access")
        settings.set(Key.CloudRefreshToken, "refresh")
        settings.set(Key.CloudExpiresAt, Long.MAX_VALUE.toString())
        settings.set(Key.DataOwnerId, me)
        val auth = AuthRepository(config, SupabaseAuth(config, cloud), settings)
        return SyncEngine(config, auth, LocalTables(db), CloudRest(config, cloud), settings)
    }

    @Before fun open() = runBlocking {
        phoneA = newPhone()
        phoneB = newPhone()
    }

    @After fun close() {
        phoneA.close()
        phoneB.close()
    }

    /** What a phone holds that should match the other phone: synced tables, without phone-only columns and this phone's own settings. */
    private fun snapshot(db: AppDatabase) = EveryTable.snapshot(
        db.openHelper.writableDatabase,
        skipTables = EveryTable.tables(db.openHelper.writableDatabase).filter { it !in CloudTables.SYNC_ORDER }.toSet(),
        skipColumns = mapOf("*" to setOf(CloudTables.SYNC_STATUS)) + CloudTables.PHONE_ONLY_COLUMNS,
        rowFilter = { table, row -> table != "settings" || (row["scope"] != "DEVICE" && row["key"] !in CloudTables.SESSION_SETTING_KEYS) },
    )

    @Test fun everySyncedTableComesBackOnANewPhone() = runTest {
        // A new table must be either synced or listed as phone-only, so it can't be forgotten.
        EveryTable.tables(phoneA.openHelper.writableDatabase).forEach { t ->
            assertTrue("$t is neither synced nor phone-only", t in CloudTables.SYNC_ORDER || t in CloudTables.PHONE_ONLY_TABLES)
        }
        val engineA = signedIn(phoneA)
        EveryTable.fill(phoneA.openHelper.writableDatabase, ownerId = me, skip = CloudTables.PHONE_ONLY_TABLES)
        assertTrue(engineA.run() is SyncResult.Done)
        val sent = snapshot(phoneA)
        // Every synced table really had rows, so none can be skipped by accident.
        CloudTables.SYNC_ORDER.forEach { t -> assertTrue("$t has no rows to check", sent[t].orEmpty().isNotEmpty()) }

        val engineB = signedIn(phoneB)
        val result = engineB.restore()
        assertTrue("Restore finished: $result", result is RestoreResult.Finished && result.sync is SyncResult.Done)
        val back = snapshot(phoneB)
        CloudTables.SYNC_ORDER.forEach { t -> assertEquals("Rows of $t", sent[t], back[t]) }
    }
}
