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
import com.darsh.expensetracker.feature.transactions.data.TemplateQuickAdd
import com.darsh.expensetracker.feature.transactions.data.TemplateRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryType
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
import java.time.LocalDateTime
import java.time.YearMonth

/** Spec 12.4: templates made from scratch, and widget buttons that add them, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class TemplateQuickAddTest {
    private lateinit var db: AppDatabase
    private lateinit var templates: TemplateRepository
    private lateinit var entries: EntryRepository
    private lateinit var settings: SettingsStore
    private lateinit var quick: TemplateQuickAdd

    private val now = LocalDateTime.of(2026, 12, 12, 16, 15)
    private val month = YearMonth.of(2026, 12)
    private val chai = EntryDraft(
        type = EntryType.EXPENSE, amountPaise = 20_00, categoryId = "cat_food", subcategoryId = null,
        accountId = "cash", toAccountId = null, note = "Chai", tags = emptyList(),
    )
    private val cash = AccountEntity(
        id = "cash", createdAt = 1, updatedAt = 1, name = "Cash", type = "CASH", icon = "Cash", color = "#2E7D32",
        openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
    )

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        templates = TemplateRepository(db.templateDao())
        settings = SettingsStore(db.settingsDao())
        entries = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), settings, db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        val categories = CategoryRepository(db.categoryDao())
        categories.ensureStarterSet()
        db.accountDao().upsert(cash)
        quick = TemplateQuickAdd(templates, entries, categories, settings)
        com.darsh.expensetracker.core.common.ClockStyle.is24Hour = false
    }

    @After
    fun close() = db.close()

    @Test fun aTemplateMadeFromScratchAddsNoEntry() = runTest {
        templates.create("Chai ₹20", chai).getOrThrow()
        assertEquals(listOf("Chai ₹20"), templates.observe().first().map { it.name })
        assertTrue(entries.observeMonth(month).first().isEmpty())
    }

    @Test fun aTemplateCanBeChanged() = runTest {
        val id = templates.create("Chai ₹20", chai).getOrThrow()
        templates.update(id, "Chai ₹25", chai.copy(amountPaise = 25_00)).getOrThrow()
        val t = templates.get(id)!!
        assertEquals("Chai ₹25", t.name)
        assertEquals(25_00L, t.draft.amountPaise)
    }

    @Test fun tappingAButtonAddsOneEntryNow() = runTest {
        val id = templates.create("Chai ₹20", chai).getOrThrow()
        val outcome = quick.add(id, now, nowMs = 1_000)
        assertTrue(outcome is TemplateQuickAdd.Outcome.Added)
        val added = entries.observeMonth(month).first().single()
        assertEquals(20_00L, added.amountPaise)
        assertEquals("2026-12-12", added.date)
        assertEquals("cat_food", added.categoryId)
        assertEquals("Cash", added.accountName)
        assertEquals(1, templates.get(id)!!.useCount)
        assertEquals("open:${added.id}" to "Added Chai ₹20 at 4:15 PM", quick.lastAdded("2026-12-12"))
        assertNull(quick.lastAdded("2026-12-13"))
    }

    @Test fun aSecondTapWithinThreeSecondsAddsNothing() = runTest {
        val id = templates.create("Chai ₹20", chai).getOrThrow()
        quick.add(id, now, nowMs = 1_000)
        assertEquals(TemplateQuickAdd.Outcome.Ignored, quick.add(id, now, nowMs = 2_500))
        assertEquals(1, entries.observeMonth(month).first().size)
        quick.add(id, now, nowMs = 4_100)
        assertEquals(2, entries.observeMonth(month).first().size)
    }

    @Test fun noAmountNeedsTheCard() = runTest {
        val id = templates.create("Metro", chai.copy(amountPaise = null)).getOrThrow()
        assertEquals(TemplateQuickAdd.Outcome.NeedsForm(id, EntryType.EXPENSE), quick.add(id, now, nowMs = 1_000))
        assertTrue(entries.observeMonth(month).first().isEmpty())
    }

    @Test fun anArchivedAccountNeedsTheForm() = runTest {
        val id = templates.create("Chai ₹20", chai).getOrThrow()
        db.accountDao().upsert(cash.copy(isArchived = true, updatedAt = 2))
        assertTrue(quick.add(id, now, nowMs = 1_000) is TemplateQuickAdd.Outcome.NeedsForm)
        assertTrue(entries.observeMonth(month).first().isEmpty())
    }

    @Test fun aDeletedTemplateIsGone() = runTest {
        val id = templates.create("Chai ₹20", chai).getOrThrow()
        templates.delete(id)
        assertEquals(TemplateQuickAdd.Outcome.Gone, quick.add(id, now, nowMs = 1_000))
    }
}
