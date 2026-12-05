package com.darsh.expensetracker.feature.subscriptions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.subscriptions.data.SubscriptionRepository
import com.darsh.expensetracker.feature.subscriptions.domain.BillingCycle
import com.darsh.expensetracker.feature.subscriptions.domain.Subscriptions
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
import java.time.ZoneId

/** Spec 4.4 checks with a real database: renewals are added once, on their own dates. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class SubscriptionRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: SubscriptionRepository
    private fun d(m: Int, day: Int, y: Int = 2026) = LocalDate.of(y, m, day)

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = SubscriptionRepository(db)
        db.accountDao().upsert(
            AccountEntity(
                id = "card", createdAt = 1, updatedAt = 1, name = "HDFC card", type = "CREDIT_CARD", icon = "CreditCard", color = "#2E7D32",
                openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After fun close() = db.close()

    private suspend fun netflix(due: String = "2026-12-05", cycle: BillingCycle = BillingCycle.MONTHLY, auto: Boolean = true): String {
        val f = Subscriptions.Form(name = "Netflix", amountText = "649", cycle = cycle, nextDue = due, accountId = "card", autoCreate = auto)
        return repo.save(null, f, Subscriptions.validate(f) as Subscriptions.Check.Valid)
    }

    private suspend fun payments(id: String) = repo.observePayments(id).first().map { it.date }

    @Test fun dueTodayAddsOneExpenseAndMovesToNextMonth() = runTest {
        val id = netflix()
        val notices = repo.addDue(d(12, 5))
        assertEquals("Netflix", notices.single().title)
        assertEquals("₹649 added", notices.single().text)
        assertEquals(listOf("2026-12-05"), payments(id))
        assertEquals("2027-01-05", repo.get(id)!!.nextDueDate)
        val t = db.transactionDao().get(repo.observePayments(id).first().single().id)!!
        assertEquals("EXPENSE", t.type)
        assertEquals(649_00L, t.amountPaise)
        assertEquals("card", t.accountId)
        assertEquals(id, t.subscriptionId)
    }

    @Test fun runningTwiceTheSameDayAddsNothingMore() = runTest {
        val id = netflix()
        repo.addDue(d(12, 5))
        assertTrue(repo.addDue(d(12, 5)).isEmpty())
        assertEquals(1, payments(id).size)
    }

    @Test fun phoneOffForWeeksAddsEachRenewalOnItsOwnDate() = runTest {
        val id = netflix(due = "2026-12-01", cycle = BillingCycle.WEEKLY)
        repo.addDue(d(12, 20))
        assertEquals(listOf("2026-12-15", "2026-12-08", "2026-12-01"), payments(id))
        assertEquals("2026-12-22", repo.get(id)!!.nextDueDate)
    }

    @Test fun the31stComesBackAfterFebruary() = runTest {
        val id = netflix(due = "2027-01-31")
        repo.addDue(d(1, 31, 2027))
        assertEquals("2027-02-28", repo.get(id)!!.nextDueDate)
        repo.addDue(d(2, 28, 2027))
        assertEquals("2027-03-31", repo.get(id)!!.nextDueDate)
    }

    @Test fun cancelledAddsNothing() = runTest {
        val id = netflix()
        repo.setActive(id, false)
        assertTrue(repo.addDue(d(12, 5)).isEmpty())
        assertTrue(payments(id).isEmpty())
    }

    @Test fun archivedAccountAddsNothing() = runTest {
        val id = netflix()
        db.accountDao().upsert(db.accountDao().get("card")!!.copy(isArchived = true))
        assertTrue(repo.addDue(d(12, 5)).isEmpty())
        assertEquals("2026-12-05", repo.get(id)!!.nextDueDate)
    }

    @Test fun addedByHandNotAutomatically() = runTest {
        val id = netflix(auto = false)
        assertTrue(repo.addDue(d(12, 5)).isEmpty())
        val reminder = repo.planned(d(12, 5), ZoneId.of("Asia/Kolkata")).single()
        assertEquals("sub_pay:$id", reminder.notice.openRoute)
    }

    @Test fun markPaidLinksTheEntryAndMovesTheDate() = runTest {
        val id = netflix(auto = false)
        // A hand-made expense, as the entry screen would save it.
        val other = netflix(due = "2026-12-05")
        repo.addDue(d(12, 5))
        val entryId = repo.observePayments(other).first().single().id
        repo.markPaid(id, entryId, d(12, 5))
        assertEquals("2027-01-05", repo.get(id)!!.nextDueDate)
        assertEquals(id, db.transactionDao().get(entryId)!!.subscriptionId)
    }

    /** Spec 6.4: a monthly subscription on the 20th is listed once in the next 30 days, on the 20th. */
    @Test fun upcomingListsEachRenewalInTheWindow() = runTest {
        netflix(due = "2026-12-20")
        val items = repo.upcoming(d(12, 5), d(1, 4, 2027))
        assertEquals(listOf(d(12, 20)), items.map { it.date })
        assertEquals(649_00L, items.single().amountPaise)
    }
}
