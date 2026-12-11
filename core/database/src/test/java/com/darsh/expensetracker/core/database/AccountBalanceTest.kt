package com.darsh.expensetracker.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.UUID

/** Checks from specs/v0.2/2.1-accounts.md: live balances. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AccountBalanceTest {
    private lateinit var db: AppDatabase

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
    }

    @After
    fun close() = db.close()

    private suspend fun account(id: String, opening: Long, openingDate: String = "2026-01-01", type: String = "BANK") =
        db.accountDao().upsert(
            AccountEntity(
                id = id, createdAt = 1, updatedAt = 1, name = id, type = type, icon = "Bank", color = "#2E7D32",
                openingBalancePaise = opening, openingDate = openingDate, includeInNetWorth = true,
                isArchived = false, sortOrder = 0,
            ),
        )

    private suspend fun entry(
        type: String,
        amount: Long,
        account: String?,
        to: String? = null,
        date: String = "2026-06-01",
        direction: String? = null,
        deleted: Boolean = false,
    ): String {
        val id = UUID.randomUUID().toString()
        db.transactionDao().upsert(
            TransactionEntity(
                id = id, createdAt = 1, updatedAt = 1, isDeleted = deleted, type = type, amountPaise = amount,
                mySharePaise = amount, date = date, time = null, accountId = account, toAccountId = to,
                categoryId = null, subcategoryId = null, note = null, direction = direction, personId = null,
                paidByPersonId = null, refundOfId = null, recurringRuleId = null, subscriptionId = null,
                incomeSourceId = null, sipId = null,
            ),
        )
        return id
    }

    private suspend fun balance(id: String) = db.accountDao().observeWithBalances().first().single { it.id == id }.balancePaise

    @Test fun openingPlusIncomeMinusExpense() = runTest {
        account("bank", 1_000_00)
        entry("INCOME", 500_00, "bank")
        entry("EXPENSE", 200_00, "bank")
        assertEquals(1_300_00L, balance("bank"))
    }

    @Test fun transferMovesMoneyAndKeepsTheTotal() = runTest {
        account("bank", 10_000_00)
        account("cash", 0)
        entry("TRANSFER", 300_00, "bank", to = "cash")
        assertEquals(9_700_00L, balance("bank"))
        assertEquals(300_00L, balance("cash"))
        assertEquals(10_000_00L, db.accountDao().observeWithBalances().first().sumOf { it.balancePaise })
    }

    @Test fun trashedEntriesDontCount() = runTest {
        account("bank", 0)
        entry("EXPENSE", 100_00, "bank", deleted = true)
        assertEquals(0L, balance("bank"))
    }

    @Test fun entriesBeforeTheOpeningDateDontCount() = runTest {
        account("bank", 5_000_00, openingDate = "2026-06-01")
        entry("EXPENSE", 100_00, "bank", date = "2026-05-31")
        entry("EXPENSE", 100_00, "bank", date = "2026-06-01")
        assertEquals(4_900_00L, balance("bank"))
    }

    @Test fun refundsAndDebtsMoveTheBalance() = runTest {
        account("upi", 0)
        entry("REFUND", 499_00, "upi")
        entry("DEBT", 100_00, "upi", direction = "OUT")
        entry("DEBT", 40_00, "upi", direction = "IN")
        assertEquals(439_00L, balance("upi"))
    }

    @Test fun cardBalancesAreTheSameAsInTheFullList() = runTest {
        account("hdfc", 1_000_00)
        account("card", 0, type = "CREDIT_CARD")
        entry("EXPENSE", 300_00, "card")
        entry("TRANSFER", 100_00, "hdfc", to = "card")
        val cards = db.accountDao().cardsWithBalancesOnce()
        assertEquals(listOf("card"), cards.map { it.id })
        assertEquals(db.accountDao().observeWithBalancesOnce().single { it.id == "card" }, cards.single())
        assertEquals(-200_00L, cards.single().balancePaise)
    }
}
