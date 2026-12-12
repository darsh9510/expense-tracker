package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.data.RecurringUpcoming
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.RecurringRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Frequency
import com.darsh.expensetracker.feature.transactions.domain.RecurringMode
import com.darsh.expensetracker.feature.transactions.domain.RecurringRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Checks from specs/v0.2/2.7-recurring.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RecurringRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var entries: EntryRepository
    private lateinit var recurring: RecurringRepository

    private val salary = EntryDraft(EntryType.INCOME, 50_000_00, "cat_salary", null, "hdfc", null, "Salary", emptyList())

    private fun rule(frequency: Frequency = Frequency.DAILY, start: String = "2026-12-01", mode: RecurringMode = RecurringMode.AUTO,
                     dayOfMonth: Int? = null) =
        RecurringRule("", "Salary", salary, frequency, 1, emptySet(), dayOfMonth, start, null, start, mode, false)

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        entries = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        val categories = CategoryRepository(db.categoryDao())
        categories.ensureStarterSet()
        recurring = RecurringRepository(db.recurringDao(), entries, categories)
        account("hdfc")
    }

    private suspend fun account(id: String, archived: Boolean = false) = db.accountDao().upsert(
        AccountEntity(
            id = id, createdAt = 1, updatedAt = 1, name = id.uppercase(), type = "BANK", icon = "Bank", color = "#2E7D32",
            openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = archived, sortOrder = 0,
        ),
    )

    @After
    fun close() = db.close()

    private suspend fun december() = entries.observeMonth(YearMonth.of(2026, 12)).first()

    @Test fun aMonthlyRuleOnThe31stMakesEntriesOnTheLastDayOfShorterMonths() = runTest {
        recurring.save(rule(Frequency.MONTHLY, "2027-01-31", dayOfMonth = 31), today = LocalDate.of(2027, 1, 1)).getOrThrow()
        var day = LocalDate.of(2027, 1, 1)
        while (!day.isAfter(LocalDate.of(2027, 4, 30))) { recurring.runDue(day); day = day.plusDays(1) }
        val made = (1..4).flatMap { m -> entries.observeMonth(YearMonth.of(2027, m)).first() }.map { it.date }.sorted()
        assertEquals(listOf("2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30"), made)
    }

    @Test fun runningTheJobTwiceOnTheSameDayCreatesNothingExtra() = runTest {
        recurring.save(rule()).getOrThrow()
        recurring.runDue(LocalDate.of(2026, 12, 5))
        recurring.runDue(LocalDate.of(2026, 12, 5))
        assertEquals(5, december().size)
    }

    @Test fun afterTenDaysOffADailyRuleCreatesExactlyTen() = runTest {
        recurring.save(rule()).getOrThrow()
        recurring.runDue(LocalDate.of(2026, 12, 1))
        recurring.runDue(LocalDate.of(2026, 12, 11))
        val dates = december().map { it.date }
        assertEquals(11, dates.size)
        assertEquals(dates.distinct(), dates)
    }

    @Test fun entriesMadeByARuleAreMarkedAndKeepTheirDetails() = runTest {
        val id = recurring.save(rule(Frequency.MONTHLY, dayOfMonth = 1)).getOrThrow()
        recurring.runDue(LocalDate.of(2026, 12, 5))
        val e = december().single()
        assertEquals(id, e.recurringRuleId)
        assertEquals(50_000_00L, e.amountPaise)
        assertEquals("2026-12-01", e.date)
        assertEquals("Salary", e.note)
    }

    @Test fun aPausedRuleCreatesNothing() = runTest {
        val id = recurring.save(rule()).getOrThrow()
        recurring.setPaused(id, true)
        recurring.runDue(LocalDate.of(2026, 12, 10))
        assertTrue(december().isEmpty())
    }

    @Test fun deletingARuleKeepsItsEntries() = runTest {
        val id = recurring.save(rule()).getOrThrow()
        recurring.runDue(LocalDate.of(2026, 12, 3))
        recurring.delete(id)
        recurring.runDue(LocalDate.of(2026, 12, 9))
        assertEquals(3, december().size)
        assertTrue(recurring.observe().first().isEmpty())
    }

    @Test fun anEntryMovedToTrashIsNotMadeAgain() = runTest {
        recurring.save(rule()).getOrThrow()
        recurring.runDue(LocalDate.of(2026, 12, 1))
        entries.moveToTrash(december().single().id)
        val ruleId = recurring.observe().first().single().id
        // Even if the rule were set back, the trashed day stays done.
        db.recurringDao().setNextDate(ruleId, "2026-12-01", 1)
        recurring.runDue(LocalDate.of(2026, 12, 1))
        assertTrue(december().isEmpty())
    }

    @Test fun remindMeMakesANotificationInsteadOfAnEntry() = runTest {
        recurring.save(rule(mode = RecurringMode.REMIND)).getOrThrow()
        val reminders = recurring.runDue(LocalDate.of(2026, 12, 2))
        assertEquals(listOf("2026-12-01", "2026-12-02"), reminders.map { it.date })
        assertTrue(december().isEmpty())
    }

    @Test fun anArchivedAccountTurnsTheEntryIntoAReminder() = runTest {
        recurring.save(rule()).getOrThrow()
        account("hdfc", archived = true)
        val reminders = recurring.runDue(LocalDate.of(2026, 12, 1))
        assertTrue(reminders.single().couldNotAdd)
        assertTrue(december().isEmpty())
    }

    @Test fun aRuleMadeFromASavedEntryDoesNotAddThatEntryAgain() = runTest {
        recurring.save(rule(Frequency.MONTHLY, dayOfMonth = 1), madeFromEntryOn = LocalDate.of(2026, 12, 1)).getOrThrow()
        recurring.runDue(LocalDate.of(2026, 12, 31))
        assertTrue(december().isEmpty())
        assertEquals("2027-01-01", recurring.observe().first().single().nextDate)
    }

    /** Spec 14.3: Paid on a "Remind me" rule moves it past that date; a rule that adds itself has no Paid button. */
    @Test fun paidOnARemindRuleMovesItOn() = runTest {
        val today = LocalDate.of(2026, 12, 1)
        val id = recurring.save(rule(Frequency.MONTHLY, "2026-12-10", RecurringMode.REMIND, dayOfMonth = 10), today = today).getOrThrow()
        val upcoming = RecurringUpcoming(recurring).upcoming(today, today.plusDays(30))
        assertEquals(listOf("rule_pay:$id:2026-12-10"), upcoming.map { it.payRoute })
        recurring.markPaid(id, LocalDate.of(2026, 12, 10))
        assertTrue(RecurringUpcoming(recurring).upcoming(today, today.plusDays(30)).isEmpty())
        // No reminder comes on the day it was already paid for.
        assertTrue(recurring.runDue(LocalDate.of(2026, 12, 10)).isEmpty())
        // Paying again for the same date changes nothing.
        recurring.markPaid(id, LocalDate.of(2026, 12, 10))
        assertEquals("2027-01-10", recurring.get(id)!!.nextDate)
    }

    @Test fun aRuleThatAddsItselfHasNoPaidButton() = runTest {
        val today = LocalDate.of(2026, 12, 1)
        recurring.save(rule(Frequency.MONTHLY, "2026-12-10", RecurringMode.AUTO, dayOfMonth = 10), today = today).getOrThrow()
        assertEquals(listOf<String?>(null), RecurringUpcoming(recurring).upcoming(today, today.plusDays(30)).map { it.payRoute })
    }
}
