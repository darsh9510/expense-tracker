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
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.HistoryAction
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
import java.time.YearMonth

/** Checks from specs/v0.2/2.9-edit-history.md, 2.10-undo.md and 2.11-trash.md. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class HistoryUndoTrashTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        db.accountDao().upsert(
            AccountEntity(
                id = "cash", createdAt = 1, updatedAt = 1, name = "Cash", type = "CASH", icon = "Cash", color = "#2E7D32",
                openingBalancePaise = 1_000_00, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After
    fun close() = db.close()

    private val month = YearMonth.of(2026, 12)
    private fun form(amount: String) = EntryForm(amountText = amount, categoryId = "cat_food", accountId = "cash", date = "2026-12-05")
    private suspend fun balance() = db.accountDao().observeWithBalances().first().single().balancePaise
    private suspend fun listed() = repo.observeMonth(month).first().map { it.id }

    // ----- 2.9 Edit history -----

    @Test fun editingTheAmountTwiceShowsThreeVersionsWithTheRightDifferences() = runTest {
        val id = repo.save(null, form("250"), now = 1).getOrThrow().id
        repo.save(id, form("280"), now = 2).getOrThrow()
        repo.save(id, form("300"), now = 3).getOrThrow()
        val versions = repo.observeHistory(id).first()
        assertEquals(listOf(1, 2, 3), versions.map { it.version })
        assertEquals(listOf(HistoryAction.CREATE, HistoryAction.EDIT, HistoryAction.EDIT), versions.map { it.action })
        assertEquals(listOf(250_00L, 280_00L, 300_00L), versions.map { it.snapshot.amountPaise })
    }

    @Test fun restoringVersion1MakesTheEntryMatchItAndAddsVersion4() = runTest {
        val id = repo.save(null, form("250").copy(tags = listOf("goa")), now = 1).getOrThrow().id
        repo.save(id, form("280"), now = 2).getOrThrow()
        repo.save(id, form("300").copy(note = "late"), now = 3).getOrThrow()
        repo.restoreVersion(id, 1, now = 4).getOrThrow()
        val entry = repo.load(id)!!
        assertEquals("250", entry.amountText)
        assertEquals("", entry.note)
        assertEquals(listOf("goa"), entry.tags)
        val versions = repo.observeHistory(id).first()
        assertEquals(4, versions.size)
        assertEquals(HistoryAction.EDIT, versions.last().action)
        assertEquals(versions.first().snapshot, versions.last().snapshot)
    }

    // ----- 2.10 Undo -----

    @Test fun addThenUndoTheEntryIsGoneFromListsAndTheBalanceIsBack() = runTest {
        val saved = repo.save(null, form("250")).getOrThrow()
        assertEquals("Saved", saved.message)
        repo.undo(saved)
        assertEquals(emptyList<String>(), listed())
        assertEquals(1_000_00L, balance())
        assertTrue(repo.observeTrash().first().any { it.row.id == saved.id }) // still recoverable
    }

    @Test fun editThenUndoTheOldValuesAreBack() = runTest {
        val id = repo.save(null, form("250").copy(tags = listOf("goa"))).getOrThrow().id
        val edit = repo.save(id, form("400").copy(note = "x")).getOrThrow()
        assertEquals("Updated", edit.message)
        repo.undo(edit)
        val back = repo.load(id)!!
        assertEquals("250", back.amountText)
        assertEquals("", back.note)
        assertEquals(listOf("goa"), back.tags)
        assertEquals(750_00L, balance())
    }

    @Test fun deleteThenUndoTheEntryIsBackInItsList() = runTest {
        val id = repo.save(null, form("250")).getOrThrow().id
        val deleted = repo.moveToTrash(id)!!
        assertEquals("Moved to Trash", deleted.message)
        assertEquals(emptyList<String>(), listed())
        repo.undo(deleted)
        assertEquals(listOf(id), listed())
        assertEquals(750_00L, balance())
    }

    // ----- 2.11 Trash -----

    @Test fun aDeletedEntryShowsInTrashAndNotInListsOrBalances() = runTest {
        val id = repo.save(null, form("250")).getOrThrow().id
        repo.moveToTrash(id, now = 99)
        val trash = repo.observeTrash().first()
        assertEquals(listOf(id), trash.map { it.row.id })
        assertEquals(99L, trash.single().deletedAt)
        assertEquals(emptyList<String>(), listed())
        assertEquals(1_000_00L, balance())
    }

    @Test fun restoreBringsItBackWithItsTags() = runTest {
        val id = repo.save(null, form("250").copy(tags = listOf("goa", "office"))).getOrThrow().id
        repo.moveToTrash(id)
        repo.restore(id)
        assertEquals(setOf("goa", "office"), repo.load(id)!!.tags.toSet())
        assertTrue(repo.observeTrash().first().isEmpty())
        assertEquals(HistoryAction.RESTORE, repo.observeHistory(id).first().last().action)
    }

    @Test fun restoringARefundWhoseExpenseIsInTrashRestoresTheExpenseToo() = runTest {
        val expense = repo.save(null, form("1999")).getOrThrow().id
        val refund = repo.save(null, EntryForm(type = EntryType.REFUND, amountText = "499", accountId = "cash", refundOfId = expense, date = "2026-12-06"))
            .getOrThrow().id
        repo.moveToTrash(expense)
        assertTrue(db.transactionDao().get(refund)!!.isDeleted)
        repo.restore(refund)
        assertFalse(db.transactionDao().get(expense)!!.isDeleted)
        assertFalse(db.transactionDao().get(refund)!!.isDeleted)
    }

    @Test fun deleteForeverRemovesItFromTheDatabaseAndRecordsATombstone() = runTest {
        val id = repo.save(null, form("250").copy(tags = listOf("goa"))).getOrThrow().id
        repo.deleteForever(id) // not in Trash: refused
        assertNotNull(db.transactionDao().get(id))
        repo.moveToTrash(id)
        repo.deleteForever(id, now = 7)
        assertNull(db.transactionDao().get(id))
        assertEquals(7L, db.historyDao().tombstone("transactions", id)!!.purgedAt)
        assertEquals(emptyList<String>(), db.transactionDao().tagLinkIds(id))
    }

    @Test fun emptyTrashDeletesEverythingInIt() = runTest {
        val a = repo.save(null, form("1")).getOrThrow().id
        val b = repo.save(null, form("2")).getOrThrow().id
        val keep = repo.save(null, form("3")).getOrThrow().id
        repo.moveToTrash(a)
        repo.moveToTrash(b)
        repo.emptyTrash()
        assertNull(db.transactionDao().get(a))
        assertNull(db.transactionDao().get(b))
        assertEquals(listOf(keep), listed())
    }
}
