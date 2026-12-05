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

/** Checks from specs/v0.3/3.4-paid-by-other.md through the real save path. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class PaidByOtherTest {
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

    private fun expense(amount: String, category: String, split: SplitForm, account: String? = "card") = EntryForm(
        type = EntryType.EXPENSE, amountText = amount, categoryId = category, accountId = account, date = "2026-12-05", split = split,
    )

    private suspend fun owes(id: String) = people.get(id)!!.balancePaise
    private suspend fun card() = db.accountDao().observeWithBalances().first().single { it.id == "card" }.balancePaise
    private suspend fun spentOn(category: String) = EntryList.summary(repo.observeMonth(YearMonth.of(2026, 12)).first(), top = 10)
        .topCategories.firstOrNull { it.categoryId == category }?.paise ?: 0

    @Test
    fun rahulPaid900ForACabAndYourShareIs300() = runTest {
        // Rahul, Priya and you, equally; Rahul paid. The account box is ignored: no money left your accounts.
        val id = repo.save(null, expense("900", "cat_transport", SplitForm(people = listOf(priya)).withPaidBy(rahul))).getOrThrow().id
        assertEquals(300_00L, spentOn("cat_transport"))
        assertEquals(10_000_00L, card())
        assertEquals(-300_00L, owes(rahul))
        assertEquals(0L, owes(priya))
        assertNull(db.transactionDao().get(id)!!.accountId)
        assertEquals(rahul, db.transactionDao().get(id)!!.paidByPersonId)
    }

    @Test
    fun afterTheDinnerYouPaidAndThisCabRahulOwesYou100() = runTest {
        repo.save(null, expense("1200", "cat_food", SplitForm(people = listOf(rahul, priya)))).getOrThrow()
        repo.save(null, expense("900", "cat_transport", SplitForm(people = listOf(priya)).withPaidBy(rahul))).getOrThrow()
        assertEquals(100_00L, owes(rahul))
    }

    @Test
    fun justYourShareWithNoAccountIsSaved() = runTest {
        val id = repo.save(null, expense("300", "cat_transport", SplitForm().withPaidBy(rahul).copy(onlyMyShare = true), account = null))
            .getOrThrow().id
        assertEquals(300_00L, spentOn("cat_transport"))
        assertEquals(-300_00L, owes(rahul))
        assertEquals(true, repo.load(id)!!.split!!.onlyMyShare)
    }

    @Test
    fun aZeroShareIsRefused() = runTest {
        val split = SplitForm(method = com.darsh.expensetracker.feature.splits.domain.SplitMethod.EXACT, people = listOf(priya), inputs = mapOf(SplitForm.ME to "0", rahul to "900"))
            .withPaidBy(rahul)
        assertEquals("Your share is ₹0, so there's nothing for you to record.", repo.save(null, expense("900", "cat_transport", split)).exceptionOrNull()?.message)
    }
}
