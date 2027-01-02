package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Search
import com.darsh.expensetracker.feature.transactions.domain.SearchForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Checks from specs/v0.2/2.12-search.md, against a real (in-memory) database with the full text index. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SearchQueryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: EntryRepository
    private lateinit var tags: TagRepository

    @Before
    fun open() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        tags = TagRepository(db.tagDao())
        repo = EntryRepository(db.transactionDao(), tags, SettingsStore(db.settingsDao()), db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        CategoryRepository(db.categoryDao()).ensureStarterSet()
        listOf("cash" to "Cash", "hdfc" to "HDFC Savings").forEach { (id, name) ->
            db.accountDao().upsert(
                AccountEntity(
                    id = id, createdAt = 1, updatedAt = 1, name = name, type = "BANK", icon = "Bank", color = "#2E7D32",
                    openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
                ),
            )
        }
    }

    @After
    fun close() = db.close()

    private var created = 0L

    private suspend fun entry(
        id: String, paise: Long, date: String, note: String? = null, type: String = "EXPENSE",
        cat: String? = "cat_food", sub: String? = null, account: String = "cash", to: String? = null, deleted: Boolean = false,
    ) {
        db.transactionDao().upsert(
            TransactionEntity(
                id = id, createdAt = ++created, updatedAt = 1, isDeleted = deleted, deletedAt = if (deleted) 5 else null,
                type = type, amountPaise = paise, mySharePaise = paise, date = date, time = null, accountId = account,
                toAccountId = to, categoryId = cat, subcategoryId = sub, note = note, direction = null, personId = null,
                paidByPersonId = null, refundOfId = null, recurringRuleId = null, subscriptionId = null,
                incomeSourceId = null, sipId = null,
            ),
        )
    }

    private suspend fun find(form: SearchForm): List<String> = repo.search(Search.request(form)!!).first().map { it.id }

    @Test fun dmartFindsDMartInTheNote() = runTest {
        entry("a", 450_00, "2026-11-02", note = "Weekly DMart run")
        entry("b", 90_00, "2026-11-03", note = "Auto")
        assertEquals(listOf("a"), find(SearchForm(text = "dmart")))
    }

    @Test fun partOfAWordFindsNotesAndCategoryNames() = runTest {
        entry("a", 100_00, "2026-11-01", note = "Weekly DMart run")
        entry("b", 200_00, "2026-11-02", sub = "cat_food_groceries")
        entry("c", 300_00, "2026-11-03", cat = "cat_transport")
        assertEquals(listOf("a"), find(SearchForm(text = "mart")))
        assertEquals(listOf("b"), find(SearchForm(text = "grocer")))
        assertEquals(listOf("b", "a"), find(SearchForm(text = "FOOD")))
    }

    @Test fun accountNamesAndTagsAreSearched() = runTest {
        entry("a", 100_00, "2026-11-01", account = "hdfc")
        entry("b", 200_00, "2026-11-02")
        tags.tagEntry("b", tags.findOrCreate("Goa trip")!!, 1)
        assertEquals(listOf("a"), find(SearchForm(text = "hdfc")))
        assertEquals(listOf("b"), find(SearchForm(text = "goa")))
    }

    @Test fun anAmountInTheTextFindsThatExactAmount() = runTest {
        entry("a", 500_00, "2026-11-01")
        entry("b", 5_000_00, "2026-11-02")
        entry("c", 250_00, "2026-11-03", note = "500 ml milk")
        assertEquals(listOf("c", "a"), find(SearchForm(text = "500")))
    }

    @Test fun amountRangeAndOctoberFindOnlyOctoberEntriesInThatRange() = runTest {
        entry("in1", 100_00, "2026-10-01")
        entry("in2", 499_99, "2026-10-31")
        entry("in3", 500_00, "2026-10-15")
        entry("tooBig", 500_01, "2026-10-10")
        entry("tooSmall", 99_99, "2026-10-10")
        entry("sept", 200_00, "2026-09-30")
        entry("nov", 200_00, "2026-11-01")
        val found = find(
            SearchForm(minText = "100", maxText = "500", fromDate = LocalDate.of(2026, 10, 1), toDate = LocalDate.of(2026, 10, 31)),
        )
        assertEquals(listOf("in2", "in3", "in1"), found)
    }

    @Test fun theTypeFilterKeepsOnlyThatType() = runTest {
        entry("a", 100_00, "2026-11-01")
        entry("b", 100_00, "2026-11-02", type = "INCOME", cat = "cat_salary")
        assertEquals(listOf("b"), find(SearchForm(minText = "1", type = EntryType.INCOME)))
    }

    /** Spec 21.4: a transfer is found from either of its accounts, and two accounts find the entries of both. */
    @Test fun theAccountFilterFindsBothSidesOfATransfer() = runTest {
        entry("c", 100_00, "2026-11-01")
        entry("h", 100_00, "2026-11-02", account = "hdfc")
        entry("t", 100_00, "2026-11-03", type = "TRANSFER", cat = null, account = "cash", to = "hdfc")
        assertEquals(listOf("t", "h"), find(SearchForm(accountIds = setOf("hdfc"))))
        assertEquals(listOf("t", "c"), find(SearchForm(accountIds = setOf("cash"))))
        assertEquals(listOf("t", "h", "c"), find(SearchForm(accountIds = setOf("cash", "hdfc"))))
        assertEquals(listOf("t"), find(SearchForm(type = EntryType.TRANSFER, accountIds = setOf("hdfc"))))
    }

    @Test fun entriesInTrashAreNeverFound() = runTest {
        entry("a", 100_00, "2026-11-01", note = "DMart")
        entry("gone", 100_00, "2026-11-02", note = "DMart", deleted = true)
        assertEquals(listOf("a"), find(SearchForm(text = "dmart")))
        assertEquals(listOf("a"), find(SearchForm(text = "100")))
    }

    @Test fun anEditedNoteIsFoundByItsNewWordsOnly() = runTest {
        entry("a", 100_00, "2026-11-01", note = "Swiggy")
        entry("a", 100_00, "2026-11-01", note = "Zomato")
        assertEquals(emptyList<String>(), find(SearchForm(text = "swiggy")))
        assertEquals(listOf("a"), find(SearchForm(text = "zomato")))
    }

    @Test fun theResultsTotalMatchesAddingThemByHand() = runTest {
        entry("a", 450_00, "2026-11-02", note = "DMart")
        entry("b", 120_50, "2026-10-03", note = "DMart snacks")
        entry("c", 80_00, "2026-10-04", note = "DMart", type = "REFUND", cat = "cat_cashback")
        val rows = repo.search(Search.request(SearchForm(text = "dmart"))!!).first()
        val res = Search.results(rows)
        assertEquals(450_00L + 120_50L, res.spentPaise)
        assertEquals(80_00L, res.receivedPaise)
        assertEquals(2, res.months.size)
    }
}
