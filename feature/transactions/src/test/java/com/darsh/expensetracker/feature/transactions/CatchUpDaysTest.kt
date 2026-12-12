package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.CatchUp
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Spec 13.7 against a real in-memory database: which recent days have an entry you added yourself. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CatchUpDaysTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private val today = LocalDate.of(2026, 12, 13)
    private fun d(day: Int) = LocalDate.of(2026, 12, day)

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

    private suspend fun save(date: LocalDate, rule: String? = null) =
        repo.save(null, EntryForm(type = EntryType.EXPENSE, amountText = "100", categoryId = "cat_food", accountId = "cash", date = date.toString()), recurringRuleId = rule).getOrThrow()

    @Test fun onlyDaysWithEntriesYouAddedCount() = runTest {
        for (day in listOf(6, 7, 10, 11, 12)) save(d(day))
        // Tuesday has only a recurring entry, so it is still missed.
        save(d(8), rule = "rule_rent")
        // Wednesday's entry went to Trash.
        repo.moveToTrash(save(d(9)).id)
        val hand = repo.observeHandDays(today.minusDays(7), today.minusDays(1)).first()
        assertEquals(setOf(d(6), d(7), d(10), d(11), d(12)), hand)
        val missed = CatchUp.missed(today, repo.observeFirstDate().first(), hand, emptySet())
        assertEquals("Nothing added on Tue and Wed.", CatchUp.line(missed))
    }

    @Test fun addingAnEntryOnAMissedDayDropsIt() = runTest {
        for (day in listOf(6, 7, 9, 10, 11, 12)) save(d(day))
        assertEquals(listOf(d(8)), CatchUp.missed(today, d(6), repo.observeHandDays(d(6), d(12)).first(), emptySet()))
        save(d(8))
        assertEquals(emptyList<LocalDate>(), CatchUp.missed(today, d(6), repo.observeHandDays(d(6), d(12)).first(), emptySet()))
    }
}
