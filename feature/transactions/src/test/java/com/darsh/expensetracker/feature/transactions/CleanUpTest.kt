package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.CleanUpRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.CleanUp
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checks from specs/v0.9/9.4-clean-up.md. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CleanUpTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private lateinit var settings: SettingsStore
    private lateinit var cleanUp: CleanUpRepository
    private val day = CleanUp.DAY_MS
    private val now = 1_000 * day

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), settings, db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        cleanUp = CleanUpRepository(db.transactionDao(), db.historyDao(), repo, settings)
        db.accountDao().upsert(
            AccountEntity(
                id = "cash", createdAt = 1, updatedAt = 1, name = "Cash", type = "CASH", icon = "Cash", color = "#2E7D32",
                openingBalancePaise = 1_000_00, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After
    fun close() = db.close()

    private suspend fun trashed(daysAgo: Long, amount: String = "100"): String {
        val id = repo.save(null, EntryForm(amountText = amount, categoryId = "cat_food", accountId = "cash", date = "2026-12-05"), now = now - daysAgo * day - 1).getOrThrow().id
        repo.moveToTrash(id, now - daysAgo * day)
        return id
    }

    @Test fun onlyTheEntryPast90DaysIsRemovedWithATombstone() = runTest {
        val old = trashed(91)
        val recent = trashed(89)
        assertEquals(1, cleanUp.run(now))
        assertNull(db.transactionDao().get(old))
        assertNotNull(db.historyDao().tombstone("transactions", old))
        assertNotNull(db.transactionDao().get(recent))
        assertEquals(now to 1, cleanUp.observeLast().first())
    }

    @Test fun historyGoes90DaysAfterDeleteForeverAndLiveHistoryStays() = runTest {
        val live = repo.save(null, EntryForm(amountText = "50", categoryId = "cat_food", accountId = "cash", date = "2024-12-05"), now = now - 730 * day).getOrThrow().id
        val gone = trashed(200)
        repo.deleteForever(gone, now - 91 * day)
        val soon = trashed(100)
        repo.deleteForever(soon, now - 10 * day)
        cleanUp.run(now)
        val left = db.query("SELECT transaction_id FROM transaction_history", null).use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }
        assertFalse(gone in left)
        assertTrue(soon in left)
        assertTrue(live in left)
        assertNotNull(db.query("SELECT 1 FROM sync_tombstones WHERE table_name = 'transaction_history'", null).use { c -> if (c.moveToFirst()) 1 else null })
    }

    @Test fun neverRemovesNothing() = runTest {
        cleanUp.setKeepDays(null)
        val old = trashed(1_000 - 1)
        assertEquals(0, cleanUp.run(now))
        assertNotNull(db.transactionDao().get(old))
    }

    @Test fun aTrashedRefundGoesWithItsTrashedExpense() = runTest {
        val expense = repo.save(null, EntryForm(amountText = "999", categoryId = "cat_food", accountId = "cash", date = "2026-12-05"), now = now - 100 * day).getOrThrow().id
        val refund = repo.save(null, EntryForm(type = EntryType.REFUND, amountText = "499", accountId = "cash", refundOfId = expense, date = "2026-12-06"), now = now - 100 * day).getOrThrow().id
        repo.moveToTrash(expense, now - 95 * day)
        assertTrue(db.transactionDao().get(refund)!!.isDeleted)
        assertEquals(2, cleanUp.countDue(90, now))
        assertEquals(2, cleanUp.run(now))
        assertNull(db.transactionDao().get(expense))
        assertNull(db.transactionDao().get(refund))
    }

    @Test fun trashShowsWhenEachEntryGoes() = runTest {
        trashed(10)
        val item = repo.observeTrash().first().single()
        assertEquals(item.deletedAt!! + 90 * day, item.goesAt)
    }

    @Test fun rulesWithoutTheDatabase() {
        assertEquals(90, CleanUp.parse("junk"))
        assertNull(CleanUp.parse("never"))
        assertEquals(30, CleanUp.parse(CleanUp.store(30)))
        // A refund whose expense is in Trash follows the expense's date.
        val trash = listOf(CleanUp.Trashed("e", 0, null), CleanUp.Trashed("r", 50 * day, "e"))
        assertEquals(mapOf("e" to 90 * day, "r" to 90 * day), CleanUp.goesAt(trash, 90))
        assertEquals(listOf("e"), CleanUp.due(trash, 91 * day, 90))
        // Exports older than a day go; today's stay.
        assertTrue(CleanUp.isOld(now - 2 * day, now, CleanUp.EXPORT_MAX_AGE_MS))
        assertFalse(CleanUp.isOld(now - 3_600_000, now, CleanUp.EXPORT_MAX_AGE_MS))
    }
}
