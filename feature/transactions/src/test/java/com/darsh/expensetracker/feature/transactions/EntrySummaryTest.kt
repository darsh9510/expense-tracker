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
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitMethod
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntrySummaries
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 10.4 item 2: the summary page shows the same entry as the edit form. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EntrySummaryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private val food = CategoryItem("cat_food", "Food", CategoryKind.EXPENSE, null, "Food", "#FF7043", false, 0)
    private val accounts = mapOf("cash" to "Cash", "bank" to "Bank")

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        db.accountDao().upsert(
            AccountEntity(
                id = "cash", createdAt = 1, updatedAt = 1, name = "Cash", type = "CASH", icon = "Cash", color = "#2E7D32",
                openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After
    fun close() = db.close()

    @Test fun theSummaryMatchesTheSavedEntryAndCountsEdits() = runTest {
        val form = EntryForm(type = EntryType.EXPENSE, amountText = "250.50", categoryId = "cat_food", accountId = "cash",
            date = "2026-12-10", time = "13:05", note = "Lunch", tags = listOf("work"))
        val id = repo.save(null, form).getOrThrow().id
        var s = EntrySummaries.build(repo.summaryRows(id)!!, listOf(food), accounts, emptyMap())
        assertEquals(25050L, s.amountPaise)
        assertEquals("Food", s.categoryName)
        assertEquals("Cash", s.accountName)
        assertEquals("2026-12-10", s.date)
        assertEquals("13:05", s.time)
        assertEquals("Lunch", s.note)
        assertEquals(listOf("work"), s.tags)
        assertEquals(0, s.edits)
        assertNull(EntrySummaries.editsText(s.edits))

        repo.save(id, form.copy(amountText = "300")).getOrThrow()
        s = EntrySummaries.build(repo.summaryRows(id)!!, listOf(food), accounts, emptyMap())
        assertEquals(30000L, s.amountPaise)
        assertEquals("Edited once", EntrySummaries.editsText(s.edits))
    }

    @Test fun aSplitShowsEveryShareAddingUpToTheBill() = runTest {
        val pid = "p1"
        db.personDao().upsert(com.darsh.expensetracker.core.database.entity.PersonEntity(id = pid, createdAt = 1, updatedAt = 1, name = "Asha", phone = null, contactKey = null, note = null, isArchived = false))
        val split = SplitForm(method = SplitMethod.EQUAL, includeMe = true, people = listOf(pid))
        val id = repo.save(null, EntryForm(type = EntryType.EXPENSE, amountText = "1001", categoryId = "cat_food", accountId = "cash",
            date = "2026-12-10", split = split)).getOrThrow().id
        val s = EntrySummaries.build(repo.summaryRows(id)!!, listOf(food), accounts, mapOf(pid to "Asha"))
        assertTrue(s.isSplit)
        assertEquals(listOf("You", "Asha"), s.shares.map { it.name })
        assertTrue(s.shares.first().isMe)
        assertEquals(1001_00L, s.shares.sumOf { it.paise })
        assertEquals(s.mySharePaise, s.shares.first().paise)
    }

    @Test fun aTrashedEntryHasNoSummary() = runTest {
        val id = repo.save(null, EntryForm(type = EntryType.EXPENSE, amountText = "10", categoryId = "cat_food", accountId = "cash", date = "2026-12-10")).getOrThrow().id
        repo.moveToTrash(id)
        assertNull(repo.summaryRows(id))
    }
}
