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
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.data.TemplateRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Templates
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

/** Checks from specs/v0.2/2.8-templates.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class TemplateRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var templates: TemplateRepository
    private lateinit var entries: EntryRepository

    private val metro = EntryDraft(
        type = EntryType.EXPENSE, amountPaise = 40_00, categoryId = "cat_transport", subcategoryId = "cat_transport_metro_and_bus",
        accountId = "cash", toAccountId = null, note = null, tags = listOf("Office"),
    )

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        templates = TemplateRepository(db.templateDao())
        entries = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        CategoryRepository(db.categoryDao()).ensureStarterSet()
        db.accountDao().upsert(
            AccountEntity(
                id = "cash", createdAt = 1, updatedAt = 1, name = "Cash", type = "CASH", icon = "Cash", color = "#2E7D32",
                openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After
    fun close() = db.close()

    @Test fun aTemplateIsSavedAndReadBackExactly() = runTest {
        templates.create("Metro ₹40", metro).getOrThrow()
        templates.create("DMart", metro.copy(amountPaise = null, note = "Groceries at DMart")).getOrThrow()
        val saved = templates.observe().first()
        assertEquals(metro, saved.first { it.name == "Metro ₹40" }.draft)
        assertEquals(null, saved.first { it.name == "DMart" }.draft.amountPaise)
    }

    @Test fun aSecondTemplateWithTheSameNameIsRefused() = runTest {
        templates.create("Metro ₹40", metro).getOrThrow()
        assertTrue(templates.create("metro ₹40", metro).isFailure)
    }

    @Test fun theMostUsedTemplatesComeFirst() = runTest {
        val a = templates.create("Metro ₹40", metro).getOrThrow()
        val b = templates.create("Chai ₹20", metro.copy(amountPaise = 20_00)).getOrThrow()
        assertEquals(listOf(a, b), templates.observe().first().map { it.id })
        templates.countUse(b)
        assertEquals(listOf(b, a), templates.observe().first().map { it.id })
    }

    @Test fun longPressAddsItImmediatelyWithTodaysDate() = runTest {
        val id = templates.create("Metro ₹40", metro).getOrThrow()
        val t = templates.observe().first().first { it.id == id }
        val today = LocalDate.now()
        val form = Templates.fill(t.draft, today.toString(), "08:30", setOf("cash"), setOf("cat_transport", "cat_transport_metro_and_bus"))
        entries.save(null, form).getOrThrow()
        val added = entries.observeMonth(YearMonth.from(today)).first().single()
        assertEquals(today.toString(), added.date)
        assertEquals(40_00L, added.amountPaise)
        assertEquals("Metro and bus", added.subcategoryName)
    }

    @Test fun deletingATemplateKeepsItsEntries() = runTest {
        val id = templates.create("Metro ₹40", metro).getOrThrow()
        val form = Templates.fill(metro, "2026-12-05", null, setOf("cash"), setOf("cat_transport"))
        entries.save(null, form).getOrThrow()
        templates.delete(id)
        assertTrue(templates.observe().first().isEmpty())
        assertEquals(1, entries.observeMonth(YearMonth.of(2026, 12)).first().size)
    }
}
