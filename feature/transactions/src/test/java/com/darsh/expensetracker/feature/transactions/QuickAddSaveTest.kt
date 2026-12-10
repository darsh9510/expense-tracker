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
import com.darsh.expensetracker.feature.transactions.domain.QuickAdd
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

/** Spec 9.1: an entry from quick add is saved exactly like one from the entry screen. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class QuickAddSaveTest {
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

    @Test fun quickAddSavesOneExpenseWithACreatedLine() = runTest {
        val form = QuickAdd.blank(EntryType.EXPENSE, accountId = "cash", today = "2026-12-10")
            .copy(amountText = "250.50", categoryId = "cat_food")
        assertTrue(QuickAdd.canSave(form))
        val id = repo.save(null, form).getOrThrow().id
        val saved = repo.get(id)!!
        assertEquals(25050L, saved.amountPaise)
        assertEquals("cat_food", saved.categoryId)
        assertEquals("cash", saved.accountId)
        assertEquals("2026-12-10", saved.date)
        assertEquals(EntryType.EXPENSE.name, saved.type)
        assertEquals(listOf(HistoryAction.CREATE), repo.observeHistory(id).first().map { it.action })
        assertEquals(1, repo.observeMonth(YearMonth.of(2026, 12)).first().size)
    }
}
