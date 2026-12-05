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

/** Spec 4.2 with real entries: which entries count as spending, refunds and payments on a card. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CreditCardStoreTest {
    private lateinit var db: AppDatabase
    private lateinit var store: CreditCardStore
    private val today = LocalDate.of(2026, 12, 5)

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        store = CreditCardStore(db.creditCardDao(), db.accountDao())
    }

    @After fun close() = db.close()

    private suspend fun account(id: String, type: String, opening: Long = 0) = db.accountDao().upsert(
        AccountEntity(
            id = id, createdAt = 1, updatedAt = 1, name = id, type = type, icon = "Bank", color = "#2E7D32",
            openingBalancePaise = opening, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
        ),
    )

    private suspend fun entry(type: String, amount: Long, account: String?, date: String, to: String? = null, deleted: Boolean = false) =
        db.transactionDao().upsert(
            TransactionEntity(
                id = UUID.randomUUID().toString(), createdAt = 1, updatedAt = 1, isDeleted = deleted, type = type, amountPaise = amount,
                mySharePaise = amount, date = date, time = null, accountId = account, toAccountId = to,
                categoryId = null, subcategoryId = null, note = null, direction = null, personId = null,
                paidByPersonId = null, refundOfId = null, recurringRuleId = null, subscriptionId = null,
                incomeSourceId = null, sipId = null,
            ),
        )

    private suspend fun status() = store.observe { today }.first().getValue("card").status

    @Test fun billedAndUnbilledFromRealEntries() = runTest {
        account("card", "CREDIT_CARD")
        account("bank", "BANK")
        store.save("card", statementDay = 28, dueDay = 18, limitPaise = 50_000_00)
        entry("EXPENSE", 12_400_00, "card", "2026-11-20")
        entry("EXPENSE", 3_250_00, "card", "2026-11-30")
        entry("REFUND", 250_00, "card", "2026-12-01")
        entry("TRANSFER", 10_000_00, "bank", "2026-12-03", to = "card")
        entry("EXPENSE", 999_00, "card", "2026-12-02", deleted = true)
        entry("EXPENSE", 777_00, "bank", "2026-12-02")
        val s = status()
        assertEquals(12_400_00L, s.billedPaise)
        assertEquals(2_400_00L, s.billedLeft)
        assertEquals(3_000_00L, s.unbilledPaise)
        assertEquals(LocalDate.of(2026, 12, 18), s.dueDate)
        assertEquals(50_000_00L - 5_400_00L, s.availablePaise)
    }

    @Test fun owedOpeningBalanceIsOnTheFirstBill() = runTest {
        account("card", "CREDIT_CARD", opening = -2_000_00)
        store.save("card", 28, 18, null)
        assertEquals(2_000_00L, status().billedLeft)
    }

    @Test fun clearingTheDaysRemovesTheCycle() = runTest {
        account("card", "CREDIT_CARD")
        store.save("card", 28, 18, null)
        store.save("card", null, null, null)
        assertTrue(store.observe { today }.first().isEmpty())
        assertNull(store.forAccount("card"))
    }

    @Test fun savingAgainKeepsOneRow() = runTest {
        account("card", "CREDIT_CARD")
        store.save("card", 28, 18, null)
        store.save("card", 5, 25, null)
        assertEquals(1, db.creditCardDao().all().size)
        assertEquals(5, store.forAccount("card")!!.statementDay)
    }
}
