package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.PlannedUpcoming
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
import java.time.LocalDate
import java.time.YearMonth

/** Spec 21.1: the months that open, and planned entries in Coming up. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PlannedEntriesTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private val today = LocalDate.of(2027, 1, 1)

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        account("cash", 1_000_00)
        account("bank", 20_000_00)
    }

    @After
    fun close() = db.close()

    private suspend fun account(id: String, opening: Long) = db.accountDao().upsert(
        AccountEntity(
            id = id, createdAt = 1, updatedAt = 1, name = id, type = "BANK", icon = "Bank", color = "#2E7D32",
            openingBalancePaise = opening, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
        ),
    )

    private suspend fun save(type: EntryType, amount: String, date: String, to: String? = null, note: String = "") =
        repo.save(
            null,
            EntryForm(type = type, amountText = amount, categoryId = if (type == EntryType.TRANSFER) null else "cat_food", accountId = "bank", toAccountId = to, date = date, note = note),
        ).getOrThrow().id

    private suspend fun last() = repo.observeLastMonth { today }.first()

    private suspend fun comingUp() = PlannedUpcoming(repo).upcoming(today, today.plusDays(30))

    @Test fun monthsStopAtThisMonthWithNothingPlanned() = runTest {
        assertEquals(YearMonth.of(2027, 1), last())
        save(EntryType.EXPENSE, "100", "2026-12-20")
        assertEquals(YearMonth.of(2027, 1), last())
    }

    @Test fun aPlannedTransferOpensItsMonthAndTrashingItClosesIt() = runTest {
        val id = save(EntryType.TRANSFER, "5000", "2027-02-10", to = "cash")
        assertEquals(YearMonth.of(2027, 2), last())
        repo.moveToTrash(id)
        assertEquals(YearMonth.of(2027, 1), last())
    }

    @Test fun comingUpListsPlannedEntriesWithinThirtyDays() = runTest {
        save(EntryType.EXPENSE, "1", "2027-01-01", note = "Today")
        val soon = save(EntryType.EXPENSE, "500", "2027-01-31", note = "School fee")
        save(EntryType.EXPENSE, "2", "2027-02-01", note = "Too far")
        val row = comingUp().single()
        assertEquals("School fee", row.name)
        assertEquals(500_00L, row.amountPaise)
        assertEquals(MoneyFlow.OUT, row.flow)
        assertEquals("entry_view:$soon", row.openRoute)
        assertTrue(row.payRoute == null)
    }

    @Test fun aPlannedTransferOnlyMovesMoney() = runTest {
        save(EntryType.TRANSFER, "5000", "2027-01-20", to = "cash")
        val row = comingUp().single()
        assertEquals("Transfer to cash", row.name)
        assertEquals(MoneyFlow.MOVE, row.flow)
    }
}
