package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.YearMonth

/** Checks from specs/v0.2/2.13-list-home.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EntryListQueryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        CategoryRepository(db.categoryDao()).ensureStarterSet()
        listOf("cash" to 1_000_00L, "bank" to 50_000_00L).forEach { (id, opening) ->
            db.accountDao().upsert(
                AccountEntity(
                    id = id, createdAt = 1, updatedAt = 1, name = id.replaceFirstChar { it.uppercase() }, type = "BANK", icon = "Bank",
                    color = "#2E7D32", openingBalancePaise = opening, openingDate = "2026-01-01", includeInNetWorth = true,
                    isArchived = false, sortOrder = 0,
                ),
            )
        }
    }

    @After
    fun close() = db.close()

    private var created = 0L

    private suspend fun entry(id: String, type: String, paise: Long, date: String, time: String? = null,
                              account: String = "cash", to: String? = null, cat: String? = "cat_food", deleted: Boolean = false) {
        db.transactionDao().upsert(
            TransactionEntity(
                id = id, createdAt = ++created, updatedAt = 1, isDeleted = deleted, type = type, amountPaise = paise,
                mySharePaise = paise, date = date, time = time, accountId = account, toAccountId = to,
                categoryId = cat, subcategoryId = if (cat == "cat_food") "cat_food_snacks" else null, note = null,
                direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
                subscriptionId = null, incomeSourceId = null, sipId = null,
            ),
        )
    }

    @Test fun aMonthIsNewestFirstWithUntimedEntriesAtTheEndOfTheirDay() = runTest {
        entry("a", "EXPENSE", 100_00, "2026-12-05", time = "09:00")
        entry("b", "EXPENSE", 200_00, "2026-12-05", time = null)
        entry("c", "EXPENSE", 300_00, "2026-12-05", time = "21:30")
        entry("d", "EXPENSE", 400_00, "2026-12-04", time = "23:00")
        entry("old", "EXPENSE", 1_00, "2026-11-30")
        entry("gone", "EXPENSE", 1_00, "2026-12-03", deleted = true)
        val rows = repo.observeMonth(YearMonth.of(2026, 12)).first()
        assertEquals(listOf("c", "a", "b", "d"), rows.map { it.id })
        assertEquals("Food", rows.first().categoryName)
        assertEquals("Snacks", rows.first().subcategoryName)
        assertEquals("Cash", rows.first().accountName)
    }

    @Test fun transfersShowBothAccountsAndDontChangeDayTotals() = runTest {
        entry("e", "EXPENSE", 250_00, "2026-12-05")
        entry("t", "TRANSFER", 5_000_00, "2026-12-05", account = "bank", to = "cash", cat = null)
        val rows = repo.observeMonth(YearMonth.of(2026, 12)).first()
        val t = rows.single { it.id == "t" }
        assertEquals("Bank", t.accountName)
        assertEquals("Cash", t.toAccountName)
        assertEquals(250_00L, EntryList.byDay(rows).single().spentPaise)
    }

    @Test fun homeBalancesMatchTheAccountsScreen() = runTest {
        entry("e", "EXPENSE", 250_00, "2026-12-05")
        entry("i", "INCOME", 10_000_00, "2026-12-05", account = "bank", cat = "cat_salary")
        val home = repo.observeAccounts().first().associate { it.id to it.balancePaise }
        val accountsScreen = db.accountDao().observeWithBalances().first().associate { it.id to it.balancePaise }
        assertEquals(accountsScreen, home)
        assertEquals(750_00L, home["cash"])
    }

    @Test fun recentLeavesOutFutureEntries() = runTest {
        entry("now", "EXPENSE", 1_00, "2026-12-05")
        entry("planned", "EXPENSE", 1_00, "2026-12-25")
        assertEquals(listOf("now"), repo.observeRecent(5, today = "2026-12-05").first().map { it.id })
    }
}
