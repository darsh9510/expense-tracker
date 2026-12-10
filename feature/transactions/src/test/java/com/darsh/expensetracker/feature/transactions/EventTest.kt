package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.DebtRepository
import com.darsh.expensetracker.feature.splits.data.EventForm
import com.darsh.expensetracker.feature.splits.data.EventRepository
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.splits.domain.Settle
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.EventEntryTrash
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checks from specs/v0.3/3.5-events.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class EventTest {
    private lateinit var db: AppDatabase
    private lateinit var entries: EntryRepository
    private lateinit var events: EventRepository
    private lateinit var debts: DebtRepository
    private lateinit var people: PeopleRepository
    private lateinit var rahul: String
    private lateinit var priya: String
    private lateinit var goa: String

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val ledger = LedgerRepository(db.ledgerDao())
        entries = EntryRepository(
            db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(),
            SplitRepository(db.splitDao(), ledger),
        )
        events = EventRepository(db.eventDao(), EventEntryTrash(entries))
        debts = DebtRepository(db.transactionDao(), db.accountDao(), ledger)
        people = PeopleRepository(db.personDao())
        rahul = people.save(PersonForm("Rahul")).getOrThrow()
        priya = people.save(PersonForm("Priya")).getOrThrow()
        goa = events.save(EventForm("Goa trip", "2026-12-10", "2026-12-14")).getOrThrow()
        db.accountDao().upsert(
            AccountEntity(
                id = "card", createdAt = 1, updatedAt = 1, name = "Card", type = "BANK", icon = "Bank", color = "#2E7D32",
                openingBalancePaise = 50_000_00, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After
    fun close() = db.close()

    private suspend fun bill(amount: String, split: SplitForm, date: String = "2026-12-11") = entries.save(
        null,
        EntryForm(type = EntryType.EXPENSE, amountText = amount, categoryId = "cat_travel", accountId = "card", date = date, split = split),
    ).getOrThrow()

    @Test
    fun aGoaTripWithThreeBillsShowsTheTotalYourShareAndEachPersonsShare() = runTest {
        bill("3000", SplitForm(people = listOf(rahul, priya), eventId = goa)) // you 1000, Rahul 1000, Priya 1000
        bill("1200", SplitForm(people = listOf(rahul), eventId = goa)) // you 600, Rahul 600
        bill("900", SplitForm(people = listOf(priya), eventId = goa).withPaidBy(rahul)) // Rahul paid; you 300 each
        bill("500", SplitForm(people = listOf(rahul))) // not in the event

        val s = events.observeSummary(goa).first()
        assertEquals(5_100_00L, s.totalPaise)
        assertEquals(1_900_00L, s.mySharePaise)
        val byName = s.people.associateBy { it.name }
        assertEquals(1_900_00L, byName.getValue("Rahul").sharePaise)
        assertEquals(1_300_00L, byName.getValue("Priya").sharePaise)
        assertEquals(1_300_00L, byName.getValue("Rahul").balancePaise) // 1000 + 600 - 300
        assertEquals(1_000_00L, byName.getValue("Priya").balancePaise)
    }

    @Test
    fun eventBalancesAddUpWithOtherBalancesToTheOverallBalance() = runTest {
        bill("3000", SplitForm(people = listOf(rahul, priya), eventId = goa))
        bill("500", SplitForm(people = listOf(rahul)), date = "2026-12-01")
        debts.saveSettle(null, Settle.startLoan(rahul, lend = true, "2026-12-12", "card").copy(amountText = "200", eventId = goa)).getOrThrow()

        val forGoa = events.observeSummary(goa).first().people.single { it.personId == rahul }.balancePaise
        assertEquals(1_200_00L, forGoa)
        assertEquals(forGoa + 250_00L, people.get(rahul)!!.balancePaise)
    }

    @Test
    fun deletingAnEventCanKeepOrTrashItsEntries() = runTest {
        val dinner = bill("3000", SplitForm(people = listOf(rahul, priya), eventId = goa)).id
        bill("500", SplitForm(people = listOf(rahul)), date = "2026-12-01")
        assertEquals(1, events.entryCount(goa))

        // Keep the entries: the event goes, the bill stays and still counts, without the event.
        events.delete(goa, alsoEntries = false)
        assertTrue(events.observeAll().first().none { it.id == goa })
        assertFalse(db.transactionDao().get(dinner)!!.isDeleted)
        assertEquals(1_250_00L, people.get(rahul)!!.balancePaise)

        // Trash the entries: a second event's bill moves to Trash and stops counting.
        val pune = events.save(EventForm("Pune")).getOrThrow()
        val lunch = bill("600", SplitForm(people = listOf(rahul), eventId = pune)).id
        assertEquals(1, events.entryCount(pune))
        events.delete(pune, alsoEntries = true)
        assertTrue(db.transactionDao().get(lunch)!!.isDeleted)
        assertEquals(1_250_00L, people.get(rahul)!!.balancePaise)
    }

    @Test
    fun settlingTheEventClearsItsBalanceOnly() = runTest {
        bill("3000", SplitForm(people = listOf(rahul, priya), eventId = goa))
        bill("500", SplitForm(people = listOf(rahul)), date = "2026-12-01")
        debts.saveSettle(null, Settle.start(rahul, 1_000_00, "2026-12-15", "card").copy(eventId = goa)).getOrThrow()
        assertEquals(0L, events.observeSummary(goa).first().people.single { it.personId == rahul }.balancePaise)
        assertEquals(250_00L, people.get(rahul)!!.balancePaise)
    }

    @Test
    fun archivingKeepsTheBillsAndBalances() = runTest {
        bill("3000", SplitForm(people = listOf(rahul, priya), eventId = goa))
        events.setArchived(goa, true)
        assertEquals(3_000_00L, events.observeSummary(goa).first().totalPaise)
        assertEquals(1_000_00L, people.get(rahul)!!.balancePaise)
    }
}
