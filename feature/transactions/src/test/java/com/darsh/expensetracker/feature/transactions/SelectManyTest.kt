package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.CategoryEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.BulkEditor
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checks from spec 13.8 (change many entries at once), against a real in-memory database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SelectManyTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private lateinit var tags: TagRepository
    private lateinit var editor: BulkEditor

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        tags = TagRepository(db.tagDao())
        repo = EntryRepository(db.transactionDao(), tags, SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        editor = BulkEditor(db, repo)
        for (id in listOf("cash", "bank")) {
            db.accountDao().upsert(
                AccountEntity(
                    id = id, createdAt = 1, updatedAt = 1, name = id, type = "BANK", icon = "Bank", color = "#2E7D32",
                    openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
                ),
            )
        }
        for ((id, kind) in listOf("cat_food" to "EXPENSE", "cat_travel" to "EXPENSE", "cat_salary" to "INCOME")) {
            db.categoryDao().upsert(CategoryEntity(id, createdAt = 1, updatedAt = 1, name = id, kind = kind, parentId = null, icon = "Food", color = "#FF9800", isArchived = false, sortOrder = 0))
        }
    }

    @After
    fun close() = db.close()

    private suspend fun expense(cat: String = "cat_travel") =
        repo.save(null, EntryForm(type = EntryType.EXPENSE, amountText = "100", categoryId = cat, accountId = "cash", date = "2026-12-05")).getOrThrow().id

    private suspend fun transfer() =
        repo.save(null, EntryForm(type = EntryType.TRANSFER, amountText = "500", categoryId = null, accountId = "bank", toAccountId = "cash", date = "2026-12-05")).getOrThrow().id

    private suspend fun row(id: String) = db.transactionDao().get(id)!!

    @Test fun settingFoodChangesTheExpensesAndLeavesTheTransfer() = runTest {
        val ids = listOf(expense(), expense(), expense(), transfer())
        val r = editor.setCategory(ids, "cat_food", null)!!
        assertEquals("Changed 3. 1 transfer left as it was.", BulkEditor.line(r))
        ids.take(3).forEach { assertEquals("cat_food", row(it).categoryId) }
        assertEquals(null, row(ids[3]).categoryId)
    }

    @Test fun eachChangedEntryHasAHistoryLine() = runTest {
        val ids = listOf(expense(), expense())
        editor.setAccount(ids, "bank")
        ids.forEach {
            assertEquals("bank", row(it).accountId)
            assertEquals(2, db.historyDao().observe(it).first().size)
        }
    }

    @Test fun anAccountSkipsTransfers() = runTest {
        val t = transfer()
        val r = editor.setAccount(listOf(expense(), t), "bank")
        assertEquals("Changed 1. 1 transfer left as it was.", BulkEditor.line(r))
        assertEquals("bank", row(t).accountId)
        assertEquals("cash", row(t).toAccountId)
    }

    @Test fun movingFiveToTrashAndEachComesBack() = runTest {
        val ids = (1..5).map { expense() }
        assertEquals(5, editor.moveToTrash(ids).changed.size)
        ids.forEach { assertTrue(row(it).isDeleted) }
        ids.forEach { repo.restore(it) }
        ids.forEach { assertTrue(!row(it).isDeleted) }
    }

    @Test fun aTagIsAddedOnceToEachEvenIfOneHadIt() = runTest {
        val tag = tags.findOrCreate("trip")!!
        val ids = (1..4).map { expense() }
        tags.tagEntry(ids[0], tag)
        editor.tag(ids, tag, add = true)
        ids.forEach { assertEquals(listOf(tag), tags.tagIdsOf(it)) }
        // The one that already had it gains no history line.
        assertEquals(1, db.historyDao().observe(ids[0]).first().size)
        editor.tag(ids, tag, add = false)
        ids.forEach { assertTrue(tags.tagIdsOf(it).isEmpty()) }
    }
}
