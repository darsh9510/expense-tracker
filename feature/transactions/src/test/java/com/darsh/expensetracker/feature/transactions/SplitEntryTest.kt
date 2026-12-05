package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitMethod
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.YearMonth

/** Checks from specs/v0.3/3.3-split.md through the real save path, against an in-memory database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SplitEntryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private lateinit var people: PeopleRepository
    private lateinit var rahul: String
    private lateinit var priya: String

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = EntryRepository(
            db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(),
            SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())),
        )
        people = PeopleRepository(db.personDao())
        rahul = people.save(PersonForm("Rahul")).getOrThrow()
        priya = people.save(PersonForm("Priya")).getOrThrow()
        db.accountDao().upsert(
            AccountEntity(
                id = "card", createdAt = 1, updatedAt = 1, name = "Card", type = "BANK", icon = "Bank", color = "#2E7D32",
                openingBalancePaise = 10_000_00, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After
    fun close() = db.close()

    private fun dinner(amount: String = "1200", split: SplitForm? = SplitForm(people = listOf(rahul, priya))) = EntryForm(
        type = EntryType.EXPENSE, amountText = amount, categoryId = "cat_food", accountId = "card", date = "2026-12-05",
        note = "Dinner at Toit", split = split,
    )

    private suspend fun owes(id: String) = people.get(id)!!.balancePaise
    private suspend fun card() = db.accountDao().observeWithBalances().first().single { it.id == "card" }.balancePaise
    private suspend fun spent() = EntryList.summary(
        repo.observeMonth(YearMonth.of(2026, 12)).first(), repo.observeRefundsOfMonth(YearMonth.of(2026, 12)).first(),
    ).spentPaise

    @Test
    fun a1200DinnerSplitEquallyCounts400AsYourSpending() = runTest {
        repo.save(null, dinner()).getOrThrow()
        assertEquals(400_00L, spent())
        assertEquals(8_800_00L, card())
        assertEquals(400_00L, owes(rahul))
        assertEquals(400_00L, owes(priya))
    }

    @Test
    fun exactAmountsThatDontAddUpCantBeSaved() = runTest {
        val split = SplitForm(method = SplitMethod.EXACT, people = listOf(rahul), inputs = mapOf(SplitForm.ME to "500", rahul to "500"))
        assertEquals("₹200 left to assign", repo.save(null, dinner(split = split)).exceptionOrNull()?.message)
        assertEquals(0L, spent())
        assertEquals(0L, owes(rahul))
    }

    @Test
    fun editingReopensTheSplitWithTheSameMethodAndNumbers() = runTest {
        val split = SplitForm(method = SplitMethod.PERCENT, people = listOf(rahul, priya), inputs = mapOf(SplitForm.ME to "50", rahul to "30", priya to "20"))
        val id = repo.save(null, dinner("999", split)).getOrThrow().id
        assertEquals(split, repo.load(id)!!.split)
        assertEquals(299_70L, owes(rahul))
    }

    @Test
    fun editingFrom1200To1500UpdatesWhatEveryoneOwes() = runTest {
        val id = repo.save(null, dinner()).getOrThrow().id
        repo.save(id, dinner("1500")).getOrThrow()
        assertEquals(500_00L, owes(rahul))
        assertEquals(500_00L, spent())
        assertEquals(2, db.ledgerDao().forEntry(id).size)
    }

    @Test
    fun turningTheSplitOffClearsWhatTheyOwe() = runTest {
        val id = repo.save(null, dinner()).getOrThrow().id
        repo.save(id, dinner(split = null)).getOrThrow()
        assertEquals(0L, owes(rahul))
        assertEquals(1_200_00L, spent())
        assertNull(repo.load(id)!!.split)
    }

    @Test
    fun trashRemovesTheSplitsEffectAndRestoreBringsItBack() = runTest {
        val id = repo.save(null, dinner()).getOrThrow().id
        repo.moveToTrash(id)
        assertEquals(0L, owes(rahul))
        repo.restore(id)
        assertEquals(400_00L, owes(rahul))
    }

    @Test
    fun undoingAnEditPutsTheOldSplitBack() = runTest {
        val id = repo.save(null, dinner()).getOrThrow().id
        val edit = repo.save(id, dinner("1500", SplitForm(people = listOf(rahul)))).getOrThrow()
        assertEquals(750_00L, owes(rahul))
        assertEquals(0L, owes(priya))
        repo.undo(edit)
        assertEquals(400_00L, owes(rahul))
        assertEquals(400_00L, owes(priya))
    }

    @Test
    fun restoringAnOldVersionBringsItsSplitBack() = runTest {
        val id = repo.save(null, dinner()).getOrThrow().id
        repo.save(id, dinner(split = null)).getOrThrow()
        repo.restoreVersion(id, 1).getOrThrow()
        assertEquals(400_00L, owes(rahul))
    }

    @Test
    fun aRefundOfASplitBillIsSplitTheSameWay() = runTest {
        val id = repo.save(null, dinner()).getOrThrow().id
        repo.save(
            null,
            EntryForm(type = EntryType.REFUND, amountText = "300", accountId = "card", refundOfId = id, date = "2026-12-06"),
        ).getOrThrow()
        assertEquals(300_00L, spent())
        assertEquals(300_00L, owes(rahul))
        assertEquals(300_00L, owes(priya))
    }

    @Test
    fun deletingForeverClearsTheLines() = runTest {
        val id = repo.save(null, dinner()).getOrThrow().id
        repo.moveToTrash(id)
        repo.deleteForever(id)
        assertEquals(0, people.get(rahul)!!.entryCount)
    }
}
