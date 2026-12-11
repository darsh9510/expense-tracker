package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Spec 10.1: entries dated before an account's opening date. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class OpeningDateTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository

    private fun account(id: String, name: String, opening: String, balance: Long) = AccountEntity(
        id = id, createdAt = 1, updatedAt = 1, name = name, type = "CASH", icon = "Cash", color = "#2E7D32",
        openingBalancePaise = balance, openingDate = opening, includeInNetWorth = true, isArchived = false, sortOrder = 0,
        syncStatus = SyncStatus.SYNCED,
    )

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        db.accountDao().upsert(account("cash", "Cash", "2026-12-05", 0))
        db.accountDao().upsert(account("bank", "Bank", "2026-01-01", 1_000_00))
    }

    @After
    fun close() = db.close()

    private suspend fun expense(date: String, paise: String, account: String = "cash") =
        repo.save(null, EntryForm(type = EntryType.EXPENSE, amountText = paise, categoryId = "cat_food", accountId = account, date = date)).getOrThrow().id

    private suspend fun balance(id: String) = db.accountDao().observeWithBalancesOnce().first { it.id == id }.balancePaise

    @Test fun countItFromMovesOnlyTheDateAndTheEarlyEntryCounts() = runTest {
        expense("2026-12-01", "100")
        assertEquals(0L, balance("cash"))
        repo.moveOpeningDate(listOf("cash"), "2026-12-01")
        val cash = db.accountDao().get("cash")!!
        assertEquals("2026-12-01", cash.openingDate)
        assertEquals(0L, cash.openingBalancePaise)
        assertEquals(SyncStatus.PENDING, cash.syncStatus)
        assertEquals(-100_00L, balance("cash"))
    }

    @Test fun theAccountScreenListsLiveEntriesBeforeTheOpeningDate() = runTest {
        expense("2026-12-01", "10")
        expense("2026-12-02", "20")
        expense("2026-12-03", "30")
        val trashed = expense("2026-12-04", "40")
        expense("2026-12-05", "50")
        repo.moveToTrash(trashed)
        val early = db.accountDao().entriesBefore("cash", "2026-12-05")
        assertEquals(listOf("2026-12-01", "2026-12-02", "2026-12-03"), early.map { it.date })
        // Moving the opening date from 1 Dec to 10 Dec: 4 live entries fall before it.
        assertEquals(4, db.accountDao().entriesBefore("cash", "2026-12-10").size)
    }

    @Test fun aTransferInIsListedForTheToAccount() = runTest {
        repo.save(null, EntryForm(type = EntryType.TRANSFER, amountText = "500", accountId = "bank", toAccountId = "cash", date = "2026-12-04")).getOrThrow()
        assertEquals(1, db.accountDao().entriesBefore("cash", "2026-12-05").size)
        assertEquals(0, db.accountDao().entriesBefore("bank", "2026-12-05").size)
    }

    @Test fun theAccountsCheckedDependOnTheKindOfEntry() {
        val base = EntryForm(date = "2026-12-04", accountId = "cash")
        assertEquals(listOf("cash"), base.balanceAccountIds())
        assertEquals(listOf("bank", "cash"), base.copy(type = EntryType.TRANSFER, accountId = "bank", toAccountId = "cash").balanceAccountIds())
        assertEquals(emptyList<String>(), base.copy(split = SplitForm(paidBy = "p1")).balanceAccountIds())
    }
}
