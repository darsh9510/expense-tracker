package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 9.3: entries the app made by itself don't count as you logging your spending. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AddedByHandTest {
    private lateinit var db: AppDatabase

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
    }

    @After fun close() = db.close()

    private fun entry(id: String, createdAt: Long, column: String? = null) {
        val extra = column?.let { ", $it" } ?: ""
        val value = column?.let { ", 'x'" } ?: ""
        db.openHelper.writableDatabase.execSQL(
            "INSERT INTO transactions (id, user_id, created_at, updated_at, is_deleted, sync_status, type, amount_paise, my_share_paise, date$extra) " +
                "VALUES ('$id', 'local', $createdAt, $createdAt, 0, 'PENDING', 'EXPENSE', 100, 100, '2026-12-10'$value)",
        )
    }

    @Test fun onlyEntriesAddedByHandCount() = runTest {
        assertNull(db.transactionDao().lastAddedByHandAt())
        entry("lunch", createdAt = 1_000)
        entry("rent", createdAt = 2_000, column = "recurring_rule_id")
        entry("netflix", createdAt = 3_000, column = "subscription_id")
        entry("salary", createdAt = 4_000, column = "income_source_id")
        entry("sip", createdAt = 5_000, column = "sip_id")
        assertEquals(1_000L, db.transactionDao().lastAddedByHandAt())
        entry("coffee", createdAt = 6_000)
        assertEquals(6_000L, db.transactionDao().lastAddedByHandAt())
    }
}
