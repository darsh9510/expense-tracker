package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.glance.DataGlances
import com.darsh.expensetracker.core.database.testdata.EveryTable
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 10.3: the glance counts match the rows in the database, without deleted ones. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DataGlanceTest {
    private lateinit var db: AppDatabase

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    @Test fun anEmptyPhoneShowsNothing() = runTest {
        val glance = DataGlances.read(db)
        glance.counts.forEach { assertEquals(it.label, 0, it.count) }
        assertNull(glance.oldestEntry)
        assertNull(glance.newestEntry)
        assertEquals(0L, glance.balancesPaise)
    }

    @Test fun countsLeaveOutDeletedRows() = runTest {
        // Three rows in every table, the third one deleted.
        EveryTable.fill(db.openHelper.writableDatabase)
        val glance = DataGlances.read(db)
        assertEquals(DataGlances.LINES.map { it.first }, glance.counts.map { it.label })
        glance.counts.forEach { assertEquals(it.label, 2, it.count) }
        assertEquals("2026-12-01", glance.oldestEntry)
        assertEquals("2026-12-02", glance.newestEntry)
        assertEquals(db.accountDao().observeWithBalancesOnce().sumOf { it.balancePaise }, glance.balancesPaise)
    }
}
