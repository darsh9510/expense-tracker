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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.UUID

/** Spec 21.1: a planned entry changes a balance on its own date, not when it is saved. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PlannedBalanceTest {
    private lateinit var db: AppDatabase
    private val before = LocalDate.of(2027, 1, 1)
    private val due = "2027-02-10"

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        account("bank", "BANK", 50_000_00)
        account("cash", "CASH", 1_000_00)
        account("card", "CREDIT_CARD", 0)
    }

    @After fun close() = db.close()

    private suspend fun account(id: String, type: String, opening: Long) = db.accountDao().upsert(
        AccountEntity(
            id = id, createdAt = 1, updatedAt = 1, name = id, type = type, icon = "Bank", color = "#2E7D32",
            openingBalancePaise = opening, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
        ),
    )

    private suspend fun entry(type: String, amount: Long, account: String, to: String? = null, direction: String? = null, date: String = due) =
        db.transactionDao().upsert(
            TransactionEntity(
                id = UUID.randomUUID().toString(), createdAt = 1, updatedAt = 1, type = type, amountPaise = amount,
                mySharePaise = amount, date = date, time = null, accountId = account, toAccountId = to,
                categoryId = null, subcategoryId = null, note = null, direction = direction, personId = null,
                paidByPersonId = null, refundOfId = null, recurringRuleId = null, subscriptionId = null,
                incomeSourceId = null, sipId = null,
            ),
        )

    private suspend fun balance(id: String, day: String) = db.accountDao().observeWithBalancesOn(day).first().single { it.id == id }.balancePaise

    @Test fun anExpenseWaitsForItsDate() = runTest {
        entry("EXPENSE", 5_000_00, "bank")
        assertEquals(50_000_00L, balance("bank", "2027-01-01"))
        assertEquals(50_000_00L, balance("bank", "2027-02-09"))
        assertEquals(45_000_00L, balance("bank", due))
        assertEquals(50_000_00L, db.accountDao().observeWithBalancesOnce("2027-01-01").single { it.id == "bank" }.balancePaise)
    }

    @Test fun aTransferWaitsInBothAccounts() = runTest {
        entry("TRANSFER", 3_000_00, "bank", to = "cash")
        assertEquals(50_000_00L to 1_000_00L, balance("bank", "2027-01-01") to balance("cash", "2027-01-01"))
        assertEquals(47_000_00L to 4_000_00L, balance("bank", due) to balance("cash", due))
    }

    @Test fun incomeRefundsAndDebtsWaitToo() = runTest {
        entry("INCOME", 100_00, "bank")
        entry("REFUND", 10_00, "bank")
        entry("DEBT", 1_00, "bank", direction = "IN")
        entry("DEBT", 2_00, "bank", direction = "OUT")
        assertEquals(50_000_00L, balance("bank", "2027-01-01"))
        assertEquals(50_109_00L, balance("bank", due))
    }

    @Test fun aPlannedCardSpendIsNotOwedYet() = runTest {
        val store = CreditCardStore(db.creditCardDao(), db.accountDao())
        store.save("card", statementDay = 28, dueDay = 18, limitPaise = 50_000_00)
        entry("EXPENSE", 700_00, "card", date = "2026-12-30")
        entry("EXPENSE", 9_000_00, "card")
        val s = store.observe { before }.first().getValue("card").status
        assertEquals(0L, s.billedPaise)
        assertEquals(700_00L, s.unbilledPaise)
        assertEquals(s, store.current(before).getValue("card").status)
    }

    @Test fun theBalanceLineLeavesPlannedEntriesOut() = runTest {
        entry("EXPENSE", 5_000_00, "bank")
        assertEquals(0, db.transactionDao().observeMonthChanges("bank", "2027-01-01").first().size)
        assertEquals(-5_000_00L, db.transactionDao().observeMonthChanges("bank", due).first().sumOf { it.changePaise })
    }
}
