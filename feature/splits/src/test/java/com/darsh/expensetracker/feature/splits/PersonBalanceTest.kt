package com.darsh.expensetracker.feature.splits

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.LedgerLine
import com.darsh.expensetracker.feature.splits.domain.People
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checks from specs/v0.3/3.7-person-balance.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PersonBalanceTest {
    private lateinit var db: AppDatabase
    private lateinit var ledger: LedgerRepository
    private lateinit var people: PeopleRepository

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        ledger = LedgerRepository(db.ledgerDao())
        people = PeopleRepository(db.personDao())
    }

    @After
    fun close() = db.close()

    private suspend fun entry(id: String, type: String, date: String, note: String?, deleted: Boolean = false) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 0, updatedAt = 0, isDeleted = deleted, type = type, amountPaise = 0, mySharePaise = 0,
            date = date, time = null, accountId = null, toAccountId = null, categoryId = null, subcategoryId = null,
            note = note, direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
            subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    private suspend fun line(entryId: String, person: String, paise: Long, kind: LedgerKind, date: String) =
        ledger.replace(entryId, null, listOf(LedgerLine(person, paise, kind, date)), now = date.replace("-", "").toLong())

    @Test
    fun rahulsBalanceAndRunningBalancesAreRightAtEveryLine() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        entry("dinner", "EXPENSE", "2026-12-01", "Dinner at Toit"); line("dinner", rahul, 400_00, LedgerKind.SPLIT, "2026-12-01")
        entry("cab", "EXPENSE", "2026-12-02", "Cab"); line("cab", rahul, -300_00, LedgerKind.SPLIT, "2026-12-02")
        entry("loan", "DEBT", "2026-12-03", null); line("loan", rahul, 2_000_00, LedgerKind.LOAN, "2026-12-03")
        entry("paid", "DEBT", "2026-12-04", null); line("paid", rahul, -850_00, LedgerKind.SETTLEMENT, "2026-12-04")
        entry("gone", "EXPENSE", "2026-12-04", "Trashed", deleted = true); line("gone", rahul, 999_00, LedgerKind.SPLIT, "2026-12-04")

        val history = ledger.observeHistory(rahul).first()
        assertEquals(listOf("Settle up", "Loan", "Cab", "Dinner at Toit"), history.map { it.title })
        assertEquals(listOf(1_250_00L, 2_100_00L, 100_00L, 400_00L), history.map { it.runningPaise })
        assertEquals(1_250_00L, people.get(rahul)!!.balancePaise)
        assertEquals(history.first().runningPaise, people.get(rahul)!!.balancePaise)
    }

    @Test
    fun thePeopleTabTotalsAreTheSumOfPositiveAndNegativeBalances() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        val amit = people.save(PersonForm("Amit")).getOrThrow()
        val priya = people.save(PersonForm("Priya")).getOrThrow()
        entry("a", "EXPENSE", "2026-12-01", null); line("a", rahul, 400_00, LedgerKind.SPLIT, "2026-12-01")
        entry("b", "DEBT", "2026-12-01", null); line("b", amit, 3_050_00, LedgerKind.LOAN, "2026-12-01")
        entry("c", "EXPENSE", "2026-12-01", null); line("c", priya, -300_00, LedgerKind.SPLIT, "2026-12-01")
        assertEquals(3_450_00L to 300_00L, People.totals(people.observeAll().first()))
    }

    /** Spec 21.1: a planned loan changes nothing until its date. */
    @Test
    fun aPlannedLoanWaitsForItsDate() = runTest {
        val rahul = people.save(PersonForm("Rahul")).getOrThrow()
        val day = java.time.LocalDate.now().plusDays(40).toString()
        entry("lunch", "EXPENSE", "2026-12-01", "Lunch"); line("lunch", rahul, 400_00, LedgerKind.SPLIT, "2026-12-01")
        entry("later", "DEBT", day, null); line("later", rahul, 2_000_00, LedgerKind.LOAN, day)
        assertEquals(400_00L, people.get(rahul)!!.balancePaise)
        assertEquals(listOf("Lunch"), ledger.observeHistory(rahul).first().map { it.title })
        assertEquals(2_400_00L, db.personDao().observeAllOn(day).first().single().balancePaise)
    }
}
