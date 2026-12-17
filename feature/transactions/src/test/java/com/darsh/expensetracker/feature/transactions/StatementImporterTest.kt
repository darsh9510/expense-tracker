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
import com.darsh.expensetracker.feature.transactions.data.BulkEditor
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.StatementImporter
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.StatementChoice
import com.darsh.expensetracker.feature.transactions.domain.StatementLayout
import com.darsh.expensetracker.feature.transactions.domain.StatementLine
import com.darsh.expensetracker.feature.transactions.domain.StatementMemory
import com.darsh.expensetracker.feature.transactions.domain.StatementRow
import com.darsh.expensetracker.feature.transactions.domain.StatementRows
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

/** Spec 16.1 checks against a real (in-memory) database. Made-up rows only. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class StatementImporterTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private lateinit var importer: StatementImporter
    private lateinit var settings: SettingsStore

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsStore(db.settingsDao())
        repo = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), settings, db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        importer = StatementImporter(context, db, repo, settings)
        account("a", 10_000_00)
        account("b", 0)
    }

    @After
    fun close() = db.close()

    private suspend fun account(id: String, opening: Long) = db.accountDao().upsert(
        AccountEntity(
            id = id, createdAt = 1, updatedAt = 1, name = id, type = "BANK", icon = "Bank", color = "#2E7D32",
            openingBalancePaise = opening, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
        ),
    )

    private suspend fun balance(id: String) = db.accountDao().observeWithBalances().first().single { it.id == id }.balancePaise

    private fun row(i: Int, paise: Long, choice: StatementChoice, moneyIn: Boolean = false, account: String = "a") = StatementRow(
        StatementLine(i, LocalDate.of(2026, 12, 3), paise, moneyIn, "SHOP $i", "", "", ""), account, choice,
    )

    @Test fun addsTickedRowsInOneGoAndUndoMovesThemToTrash() = runTest {
        val ids = importer.add(listOf(
            row(0, 60_00, StatementChoice.Category("cat_food")),
            row(1, 500_00, StatementChoice.TransferTo("b")),
            row(2, 1_000_00, StatementChoice.Category("cat_salary"), moneyIn = true),
        )).getOrThrow()
        assertEquals(3, ids.size)
        assertEquals(10_000_00L - 60_00 - 500_00 + 1_000_00, balance("a"))
        assertEquals(500_00L, balance("b"))
        // Each side of the transfer counts as already there: out of a and into b.
        val sides = importer.existing(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
        assertEquals(4, sides.size)
        assertTrue(sides.any { it.accountId == "b" && it.moneyIn && it.paise == 500_00L })
        BulkEditor(db, repo).moveToTrash(ids)
        assertEquals(10_000_00L, balance("a"))
        assertTrue(importer.existing(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).isEmpty())
    }

    @Test fun oneBadRowMeansNothingIsAdded() = runTest {
        val result = importer.add(listOf(
            row(0, 60_00, StatementChoice.Category("cat_food")),
            // A transfer to the same account can't be saved.
            row(1, 500_00, StatementChoice.TransferTo("a")),
        ))
        assertTrue(result.isFailure)
        assertEquals(10_000_00L, balance("a"))
        assertTrue(db.transactionDao().sidesBetween("2026-01-01", "2026-12-31").isEmpty())
    }

    @Test fun matchingIsRememberedForTheSameColumns() = runTest {
        val header = listOf("Date", "Narration", "Debit", "Credit")
        val memory = StatementMemory(StatementLayout(date = "Date", debit = "Debit", credit = "Credit"), oneAccount = "a")
        importer.remember(header, memory)
        assertEquals(memory, importer.memories()[StatementRows.memoryKey(listOf("credit", "DATE", "Narration", "Debit"))])
    }
}
