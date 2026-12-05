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
import com.darsh.expensetracker.feature.splits.domain.Ledger
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.LedgerLine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checks from specs/v0.3/3.2-ledger.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LedgerRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var ledger: LedgerRepository
    private lateinit var people: PeopleRepository
    private lateinit var rahul: String
    private lateinit var priya: String

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        ledger = LedgerRepository(db.ledgerDao())
        people = PeopleRepository(db.personDao())
        rahul = people.save(PersonForm("Rahul")).getOrThrow()
        priya = people.save(PersonForm("Priya")).getOrThrow()
    }

    @After
    fun close() = db.close()

    private suspend fun bill(id: String, paise: Long, deleted: Boolean = false) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 0, updatedAt = 0, isDeleted = deleted, deletedAt = if (deleted) 1 else null, type = "EXPENSE",
            amountPaise = paise, mySharePaise = paise / 3, date = "2026-12-05", time = null, accountId = null, toAccountId = null,
            categoryId = null, subcategoryId = null, note = "Dinner", direction = null, personId = null, paidByPersonId = null,
            refundOfId = null, recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    private fun share(person: String, paise: Long) = LedgerLine(person, paise, LedgerKind.SPLIT, "2026-12-05", "Dinner")

    private suspend fun balance(id: String) = people.get(id)!!.balancePaise

    @Test
    fun aBalanceAlwaysEqualsTheSumOfThatPersonsLiveLines() = runTest {
        bill("dinner", 1_200_00)
        ledger.replace("dinner", "s1", listOf(share(rahul, 400_00), share(priya, 400_00)))
        bill("movie", 900_00)
        ledger.replace("movie", "s2", listOf(share(rahul, 300_00)))
        bill("gone", 600_00, deleted = true)
        ledger.replace("gone", "s3", listOf(share(rahul, 200_00)))

        assertEquals(700_00L, balance(rahul))
        assertEquals(Ledger.balance(ledger.observeForPerson(rahul).first()), balance(rahul))
        assertEquals(400_00L, balance(priya))
    }

    @Test
    fun editingASplitFrom1200To1500UpdatesTheLinesNotAddsNewOnes() = runTest {
        bill("dinner", 1_200_00)
        ledger.replace("dinner", "s1", listOf(share(rahul, 400_00), share(priya, 400_00)))
        val before = db.ledgerDao().forEntry("dinner").map { it.id }.sorted()

        bill("dinner", 1_500_00)
        ledger.replace("dinner", "s1", listOf(share(rahul, 500_00), share(priya, 500_00)))

        assertEquals(before, db.ledgerDao().forEntry("dinner").map { it.id }.sorted())
        assertEquals(500_00L, balance(rahul))
        assertEquals(500_00L, balance(priya))
    }

    @Test
    fun takingSomeoneOutOfASplitClearsTheirShare() = runTest {
        bill("dinner", 1_200_00)
        ledger.replace("dinner", "s1", listOf(share(rahul, 400_00), share(priya, 400_00)))
        ledger.replace("dinner", "s1", listOf(share(rahul, 600_00)))
        assertEquals(600_00L, balance(rahul))
        assertEquals(0L, balance(priya))
    }

    @Test
    fun movingASplitBillToTrashRemovesItsEffectAndRestoringBringsItBack() = runTest {
        bill("dinner", 1_200_00)
        ledger.replace("dinner", "s1", listOf(share(rahul, 400_00)))
        assertEquals(400_00L, balance(rahul))

        bill("dinner", 1_200_00, deleted = true)
        assertEquals(0L, balance(rahul))
        assertEquals(1, people.get(rahul)!!.entryCount)

        bill("dinner", 1_200_00)
        assertEquals(400_00L, balance(rahul))
    }
}
