package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.SettingsStore.Key
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Settings defaults from specs 1.8 and 1.15. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettingsStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: SettingsStore

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        store = SettingsStore(db.settingsDao())
    }

    @After
    fun close() = db.close()

    @Test fun lockIsOnByDefault() = runTest { assertTrue(store.getBoolean(Key.AppLockEnabled)) }

    @Test fun lockTimeoutIsOneMinuteByDefault() = runTest { assertEquals(60L, store.getLong(Key.AppLockTimeoutSeconds)) }

    @Test fun developerSwitchIsOffByDefault() = runTest { assertFalse(store.getBoolean(Key.DevShowUnfinished)) }

    @Test fun savedValueIsReadBackAndObserved() = runTest {
        store.set(Key.AppLockEnabled, "false")
        assertFalse(store.getBoolean(Key.AppLockEnabled))
        assertFalse(store.observeBoolean(Key.AppLockEnabled).first())
        store.set(Key.AppLockEnabled, "true")
        assertTrue(store.observeBoolean(Key.AppLockEnabled).first())
    }

    @Test fun deviceSettingsAreMarkedDeviceOnly() = runTest {
        store.set(Key.DevShowUnfinished, "true")
        assertEquals("DEVICE", db.settingsDao().get("dev_show_unfinished")?.scope)
    }
}
