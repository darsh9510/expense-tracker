package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.DebtRepository
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.LedgerLine
import com.darsh.expensetracker.feature.splits.domain.Settle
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

/** Checks from specs/v0.3/3.8-settle-up.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SettleUpTest {
    private lateinit var db: AppDatabase
    private lateinit var entries: EntryRepository
    private lateinit var debts: DebtRepository
    private lateinit var ledger: LedgerRepository
    private lateinit var people: PeopleRepository
    private lateinit var rahul: String
    private lateinit var priya: String

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        ledger = LedgerRepository(db.ledgerDao())
        entries = EntryRepository(
            db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(),
            SplitRepository(db.splitDao(), ledger),
        )
        debts = DebtRepository(db.transactionDao(), db.accountDao(), ledger)
        people = PeopleRepository(db.personDao())
        rahul = people.save(PersonForm("Rahul")).getOrThrow()
        priya = people.save(PersonForm("Priya")).getOrThrow()
        account("upi", 5_000_00)
        account("cash", 2_000_00)
        // Where we start: Rahul owes you ₹1,250 and you owe Priya ₹300, from earlier bills (dated last month).
        earlierBill("start-rahul")
        earlierBill("start-priya")
        ledger.replace("start-rahul", null, listOf(LedgerLine(rahul, 1_250_00, LedgerKind.SPLIT, "2026-11-01")))
        ledger.replace("start-priya", null, listOf(LedgerLine(priya, -300_00, LedgerKind.SPLIT, "2026-11-01")))
    }

    @After
    fun close() = db.close()

    /** A bill with no account from last month, so it moves no balance and isn't in December's totals. */
    private suspend fun earlierBill(id: String) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 0, updatedAt = 0, type = "EXPENSE", amountPaise = 0, mySharePaise = 0, date = "2026-11-01",
            time = null, accountId = null, toAccountId = null, categoryId = null, subcategoryId = null, note = null,
            direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
            subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    private suspend fun account(id: String, opening: Long) = db.accountDao().upsert(
        AccountEntity(
            id = id, createdAt = 1, updatedAt = 1, name = id, type = "BANK", icon = "Bank", color = "#2E7D32",
            openingBalancePaise = opening, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
        ),
    )

    private suspend fun balance(id: String) = db.accountDao().observeWithBalances().first().single { it.id == id }.balancePaise
    private suspend fun owes(id: String) = people.get(id)!!.balancePaise
    private suspend fun month() = EntryList.summary(entries.observeMonth(YearMonth.of(2026, 12)).first())

    @Test
    fun rahulPays500OnUpiAndThenTheRest() = runTest {
        debts.saveSettle(null, Settle.start(rahul, owes(rahul), "2026-12-05", "upi").copy(amountText = "500")).getOrThrow()
        assertEquals(5_500_00L, balance("upi"))
        assertEquals(750_00L, owes(rahul))
        assertEquals(0L, month().incomePaise)
        assertEquals(0L, month().spentPaise)

        debts.saveSettle(null, Settle.start(rahul, owes(rahul), "2026-12-06", "upi")).getOrThrow()
        assertEquals(0L, owes(rahul))
        assertEquals(6_250_00L, balance("upi"))
    }

    @Test
    fun paying300YouOwePriyaFromCash() = runTest {
        debts.saveSettle(null, Settle.start(priya, owes(priya), "2026-12-05", "cash")).getOrThrow()
        assertEquals(1_700_00L, balance("cash"))
        assertEquals(0L, owes(priya))
        assertEquals(0L, month().spentPaise)
    }

    @Test
    fun editingOrTrashingASettleUpMovesTheBalance() = runTest {
        val id = debts.saveSettle(null, Settle.start(rahul, owes(rahul), "2026-12-05", "upi").copy(amountText = "500")).getOrThrow()
        debts.saveSettle(id, debts.loadSettle(id)!!.copy(amountText = "1000")).getOrThrow()
        assertEquals(250_00L, owes(rahul))
        assertEquals(1, db.ledgerDao().forEntry(id).size)
        debts.moveToTrash(id)
        assertEquals(1_250_00L, owes(rahul))
        assertEquals(5_000_00L, balance("upi"))
        entries.restore(id)
        assertEquals(250_00L, owes(rahul))
    }

    @Test
    fun aSettleUpShowsInTheListWithWhoPaid() = runTest {
        debts.saveSettle(null, Settle.start(rahul, owes(rahul), "2026-12-05", "upi").copy(amountText = "500")).getOrThrow()
        val row = entries.observeMonth(YearMonth.of(2026, 12)).first().single()
        assertEquals("Rahul paid you", row.debtTitle)
        assertEquals(LedgerKind.SETTLEMENT.name, row.debtKind)
    }

    // Spec 3.6 Loans: the same DEBT entries, with LOAN lines.

    @Test
    fun lendingPriya2000InCash() = runTest {
        val start = owes(priya)
        debts.saveSettle(null, Settle.startLoan(priya, lend = true, "2026-12-05", "cash").copy(amountText = "2000")).getOrThrow()
        assertEquals(0L, balance("cash"))
        assertEquals(start + 2_000_00L, owes(priya))
        assertEquals(0L, month().spentPaise)
        assertEquals("Lent to Priya", entries.observeMonth(YearMonth.of(2026, 12)).first().single().debtTitle)
    }

    @Test
    fun borrowing1000FromRahulIntoHdfc() = runTest {
        account("hdfc", 10_000_00)
        val start = owes(rahul)
        val id = debts.saveSettle(null, Settle.startLoan(rahul, lend = false, "2026-12-05", "hdfc").copy(amountText = "1000")).getOrThrow()
        assertEquals(11_000_00L, balance("hdfc"))
        assertEquals(start - 1_000_00L, owes(rahul))
        assertEquals(0L, month().incomePaise)
        assertEquals(LedgerKind.LOAN, debts.loadSettle(id)!!.kind)
        debts.moveToTrash(id)
        assertEquals(start, owes(rahul))
    }
}
