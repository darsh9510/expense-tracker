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

    @Test fun developerSwitchIsOffByDefault() = runTest { assertFalse(store.getBoolean(Key.DevShowUnfinished)) }

    @Test fun savedValueIsReadBackAndObserved() = runTest {
        store.set(Key.DevShowUnfinished, "true")
        assertTrue(store.getBoolean(Key.DevShowUnfinished))
        assertTrue(store.observeBoolean(Key.DevShowUnfinished).first())
        store.set(Key.DevShowUnfinished, "false")
        assertFalse(store.observeBoolean(Key.DevShowUnfinished).first())
    }

    @Test fun deviceSettingsAreMarkedDeviceOnly() = runTest {
        store.set(Key.DevShowUnfinished, "true")
        assertEquals("DEVICE", db.settingsDao().get("dev_show_unfinished")?.scope)
    }

    @Test fun changingASavedSettingMarksItPending() = runTest {
        store.set(Key.DevShowUnfinished, "true", now = 1)
        db.openHelper.writableDatabase.execSQL("UPDATE settings SET sync_status = 'SYNCED'")
        store.set(Key.DevShowUnfinished, "false", now = 2)
        val status = db.openHelper.readableDatabase.query("SELECT sync_status FROM settings WHERE `key` = 'dev_show_unfinished'").use { it.moveToFirst(); it.getString(0) }
        assertEquals("PENDING", status)
    }

    /** Spec 11.2: your Home layout is one synced setting, so it follows you through sign-in, backups and the cloud. */
    @Test fun homeLayoutIsSyncedAndReadBack() = runTest {
        val layout = com.darsh.expensetracker.core.common.HomeLayout.DEFAULT
            .move(com.darsh.expensetracker.core.common.HomeCard.LATEST, 0)
            .withShown(com.darsh.expensetracker.core.common.HomeCard.ACCOUNTS, false)
        assertEquals("", store.getString(Key.HomeLayout))
        store.set(Key.HomeLayout, layout.encode())
        assertEquals(layout, com.darsh.expensetracker.core.common.HomeLayout.decode(store.observeString(Key.HomeLayout).first()))
        assertEquals("SYNCED", db.settingsDao().get("home_layout")?.scope)
    }
}
