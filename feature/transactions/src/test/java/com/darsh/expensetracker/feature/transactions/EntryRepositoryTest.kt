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

/** Checks from specs/v0.2/2.4-expense-income.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EntryRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var tags: TagRepository
    private lateinit var repo: EntryRepository

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        tags = TagRepository(db.tagDao())
        repo = EntryRepository(db.transactionDao(), tags, SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        account("cash", 1_000_00)
        account("bank", 20_000_00)
        account("card", -8_000_00) // a credit card owing ₹8,000 (stored negative, spec 2.1)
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

    private fun form(amount: String, account: String = "cash", type: EntryType = EntryType.EXPENSE) =
        EntryForm(type = type, amountText = amount, categoryId = "cat_food", accountId = account, date = "2026-12-05")

    /** Spec 15.5: the same type, amount, account and day; Trash doesn't count. */
    @Test fun sameAsFindsTheEarlierEntryButNotOneInTrash() = runTest {
        val first = repo.save(null, form("450")).getOrThrow()
        val key = com.darsh.expensetracker.feature.transactions.domain.SavedTwice.keyOf(form("450"), editing = false)!!
        assertEquals(listOf(first.id), repo.sameAs(key).map { it.id })
        assertTrue(repo.sameAs(key.copy(amountPaise = 451_00)).isEmpty())
        assertTrue(repo.sameAs(key.copy(date = "2026-12-04")).isEmpty())
        assertTrue(repo.sameAs(key.copy(accountId = "bank")).isEmpty())
        repo.moveToTrash(first.id)
        assertTrue(repo.sameAs(key).isEmpty())
    }

    @Test fun anExpenseOf250OnCashLowersCashBy250() = runTest {
        val saved = repo.save(null, form("250")).getOrThrow()
        assertEquals(750_00L, balance("cash"))
        val row = db.transactionDao().get(saved.id)!!
        assertEquals("EXPENSE", row.type)
        assertEquals(250_00L, row.mySharePaise)
        assertEquals("2026-12-05", row.date)
    }

    @Test fun incomeOf50000RaisesTheChosenAccount() = runTest {
        repo.save(null, form("50000", account = "bank", type = EntryType.INCOME)).getOrThrow()
        assertEquals(70_000_00L, balance("bank"))
        assertEquals(1_000_00L, balance("cash"))
    }

    @Test fun invalidFormsAreRefusedAndNothingIsSaved() = runTest {
        val r = repo.save(null, form("0"))
        assertTrue(r.isFailure)
        assertEquals("The amount must be more than ₹0.", r.exceptionOrNull()!!.message)
        assertEquals(1_000_00L, balance("cash"))
    }

    @Test fun editingTheAmountUpdatesTheAccountBalance() = runTest {
        val saved = repo.save(null, form("250")).getOrThrow()
        repo.save(saved.id, repo.load(saved.id)!!.copy(amountText = "400")).getOrThrow()
        assertEquals(600_00L, balance("cash"))
    }

    @Test fun theLastUsedAccountIsPreselectedNextTime() = runTest {
        assertNull(repo.lastAccountId())
        repo.save(null, form("10", account = "bank")).getOrThrow()
        assertEquals("bank", repo.lastAccountId())
    }

    @Test fun tagsAreSavedAndLoaded() = runTest {
        val saved = repo.save(null, form("99").copy(tags = listOf("goa", "Office"))).getOrThrow()
        assertEquals(setOf("goa", "Office"), repo.load(saved.id)!!.tags.toSet())
        repo.save(saved.id, repo.load(saved.id)!!.withoutTag("goa")).getOrThrow()
        assertEquals(listOf("Office"), repo.load(saved.id)!!.tags)
    }

    @Test fun undoOfANewEntryMovesItToTrash() = runTest {
        val saved = repo.save(null, form("250").copy(tags = listOf("goa"))).getOrThrow()
        repo.undo(saved)
        assertTrue(db.transactionDao().get(saved.id)!!.isDeleted)
        assertEquals(1_000_00L, balance("cash"))
    }

    @Test fun undoOfAnEditPutsTheOldVersionBack() = runTest {
        val saved = repo.save(null, form("250").copy(tags = listOf("goa"))).getOrThrow()
        val edit = repo.save(saved.id, repo.load(saved.id)!!.copy(amountText = "400", tags = emptyList())).getOrThrow()
        repo.undo(edit)
        assertEquals(750_00L, balance("cash"))
        assertEquals(listOf("goa"), repo.load(saved.id)!!.tags)
    }

    @Test fun deleteMovesToTrashAndTheBalanceRecovers() = runTest {
        val saved = repo.save(null, form("250")).getOrThrow()
        repo.moveToTrash(saved.id)
        assertTrue(db.transactionDao().get(saved.id)!!.isDeleted)
        assertEquals(1_000_00L, balance("cash"))
        assertNull(repo.load(saved.id))
    }

    // Spec 2.5: transfers.

    @Test fun transfer5000FromBankToCardMovesMoneyAndSpendingIsUnchanged() = runTest {
        val f = EntryForm(type = EntryType.TRANSFER, amountText = "5000", accountId = "bank", toAccountId = "card", date = "2026-12-05")
        val saved = repo.save(null, f).getOrThrow()
        assertEquals(15_000_00L, balance("bank"))
        assertEquals(-3_000_00L, balance("card"))
        val month = repo.observeMonth(java.time.YearMonth.of(2026, 12)).first()
        assertEquals(0L, com.darsh.expensetracker.feature.transactions.domain.EntryList.summary(month).spentPaise)
        assertEquals(0L, com.darsh.expensetracker.feature.transactions.domain.EntryList.summary(month).incomePaise)
        assertEquals("card", repo.load(saved.id)!!.toAccountId)
    }

    @Test fun aTransferToTheSameAccountIsRefused() = runTest {
        val f = EntryForm(type = EntryType.TRANSFER, amountText = "5000", accountId = "bank", toAccountId = "bank", date = "2026-12-05")
        assertTrue(repo.save(null, f).isFailure)
        assertEquals(20_000_00L, balance("bank"))
    }

    // Spec 2.6: refunds and cashback.

    private suspend fun shopping1999(): String =
        repo.save(null, form("1999").copy(categoryId = "cat_shopping", date = "2026-12-03")).getOrThrow().id

    private fun refundOf(expense: String?, amount: String, account: String = "bank", date: String = "2026-12-10") =
        EntryForm(type = EntryType.REFUND, amountText = amount, accountId = account, refundOfId = expense, date = date)

    @Test fun aShopping1999ExpenseWithA499RefundShowsShoppingAs1500() = runTest {
        val e = shopping1999()
        repo.save(null, refundOf(e, "499", account = "bank")).getOrThrow()
        val month = java.time.YearMonth.of(2026, 12)
        val s = com.darsh.expensetracker.feature.transactions.domain.EntryList.summary(
            repo.observeMonth(month).first(), repo.observeRefundsOfMonth(month).first(),
        )
        assertEquals(1_500_00L, s.topCategories.single { it.categoryId == "cat_shopping" }.paise)
        assertEquals(1_500_00L, s.spentPaise)
        assertEquals(20_499_00L, balance("bank")) // refunded to a different account
    }

    @Test fun aSecondRefundAboveTheRemaining1500IsRefused() = runTest {
        val e = shopping1999()
        repo.save(null, refundOf(e, "499")).getOrThrow()
        val r = repo.save(null, refundOf(e, "1500.01"))
        assertEquals("Only ₹1,500 of this expense is left to refund.", r.exceptionOrNull()?.message)
        repo.save(null, refundOf(e, "1500")).getOrThrow()
    }

    @Test fun aRefundInALaterMonthLowersTheOriginalMonth() = runTest {
        val e = shopping1999()
        repo.save(null, refundOf(e, "499", date = "2027-01-05")).getOrThrow()
        val dec = java.time.YearMonth.of(2026, 12)
        val jan = java.time.YearMonth.of(2027, 1)
        val decSpent = com.darsh.expensetracker.feature.transactions.domain.EntryList.summary(
            repo.observeMonth(dec).first(), repo.observeRefundsOfMonth(dec).first(),
        ).spentPaise
        val janSummary = com.darsh.expensetracker.feature.transactions.domain.EntryList.summary(
            repo.observeMonth(jan).first(), repo.observeRefundsOfMonth(jan).first(),
        )
        assertEquals(1_500_00L, decSpent)
        assertEquals(0L, janSummary.spentPaise)
        assertEquals(0L, janSummary.incomePaise)
    }

    @Test fun standaloneCashbackOf50RaisesTheAccountAndShowsUnderCashback() = runTest {
        val saved = repo.save(null, refundOf(null, "50", account = "cash")).getOrThrow()
        assertEquals(1_050_00L, balance("cash"))
        assertEquals("cat_cashback", db.transactionDao().get(saved.id)!!.categoryId)
    }

    @Test fun trashingAnExpenseTakesItsRefundsWithIt() = runTest {
        val e = shopping1999()
        val r = repo.save(null, refundOf(e, "499")).getOrThrow()
        repo.moveToTrash(e, now = 42)
        val refund = db.transactionDao().get(r.id)!!
        assertTrue(refund.isDeleted)
        assertEquals(42L, refund.deletedAt)
        assertEquals(20_000_00L, balance("bank"))
    }
}
