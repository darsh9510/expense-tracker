package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.AccountMoney
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.YearMonth

/** Checks from specs 13.1 (account page) and 13.2 (fix a wrong balance), against a real in-memory database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AccountPageTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private val month = YearMonth.of(2026, 12)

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

    private suspend fun balance(id: String) = db.accountDao().observeWithBalances().first().single { it.id == id }.balancePaise

    private suspend fun save(type: EntryType, amount: String, account: String, to: String? = null, date: String = "2026-12-05") =
        repo.save(null, EntryForm(type = type, amountText = amount, categoryId = if (type == EntryType.TRANSFER) null else "cat_food", accountId = account, toAccountId = to, date = date)).getOrThrow()

    @Test fun aTransferIsOutOnOneAccountAndInOnTheOther() = runTest {
        save(EntryType.TRANSFER, "500", "bank", to = "cash")
        val bank = repo.observeAccountMonth("bank", "2026-01-01", month).first()
        val cash = repo.observeAccountMonth("cash", "2026-01-01", month).first()
        assertEquals(-500_00L, bank.single().changePaise)
        assertEquals(500_00L, cash.single().changePaise)
    }

    @Test fun theMonthsInAndOutAddUpToTheChangeInBalance() = runTest {
        save(EntryType.EXPENSE, "250", "bank")
        save(EntryType.INCOME, "5000", "bank")
        save(EntryType.TRANSFER, "1000", "bank", to = "cash")
        val io = AccountMoney.inOut(repo.observeAccountMonth("bank", "2026-01-01", month).first().map { it.changePaise })
        assertEquals(5_000_00L, io.inPaise)
        assertEquals(1_250_00L, io.outPaise)
        assertEquals(balance("bank") - 20_000_00L, io.netPaise)
    }

    @Test fun theMonthChangesMatchTheBalance() = runTest {
        save(EntryType.EXPENSE, "250", "bank", date = "2026-11-03")
        save(EntryType.TRANSFER, "1000", "cash", to = "bank", date = "2026-12-01")
        val changes = repo.observeAccountMonthChanges("bank").first()
        assertEquals(-250_00L, changes[YearMonth.of(2026, 11)])
        assertEquals(1_000_00L, changes[YearMonth.of(2026, 12)])
        val months = listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12))
        assertEquals(listOf(20_000_00L, 19_750_00L, 20_750_00L), AccountMoney.closingBalances(balance("bank"), changes, months))
    }

    @Test fun aBalanceFixMovesTheBalanceButIsNeverSpending() = runTest {
        save(EntryType.EXPENSE, "100", "cash")
        val before = EntryList.summary(repo.observeMonth(month).first(), emptyList())
        val id = repo.saveBalanceFix(null, "cash", "OUT", 200_00, "2026-12-05", "Balance fix")
        assertEquals(700_00L, balance("cash"))
        val after = EntryList.summary(repo.observeMonth(month).first(), emptyList())
        assertEquals(before.spentPaise, after.spentPaise)
        assertEquals(before.incomePaise, after.incomePaise)
        assertTrue(repo.observeMonth(month).first().single { it.id == id }.isFix)
        // It shows on the account page as money out.
        assertEquals(-200_00L, repo.observeAccountMonth("cash", "2026-01-01", month).first().single { it.row.id == id }.changePaise)
    }

    @Test fun movingAFixToTrashBringsTheOldBalanceBack() = runTest {
        val id = repo.saveBalanceFix(null, "cash", "IN", 300_00, "2026-12-05", null)
        assertEquals(1_300_00L, balance("cash"))
        repo.moveToTrash(id)
        assertEquals(1_000_00L, balance("cash"))
        assertNull(repo.loadBalanceFix(id))
    }

    @Test fun aFixIsKeptInItsEditHistory() = runTest {
        val id = repo.saveBalanceFix(null, "cash", "IN", 300_00, "2026-12-05", null)
        repo.saveBalanceFix(id, "cash", "OUT", 50_00, "2026-12-05", "Bank charges")
        assertEquals(950_00L, balance("cash"))
        assertEquals(2, db.historyDao().observe(id).first().size)
    }
}
