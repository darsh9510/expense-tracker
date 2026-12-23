package com.darsh.expensetracker.feature.planning

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.CategoryEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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

/** Spec 6.1 checks with a real database: limits per month, and alerts that fire once. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BudgetRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: BudgetRepository
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 10)

    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = BudgetRepository(db)
        db.categoryDao().upsert(
            CategoryEntity("cat_food", createdAt = 1, updatedAt = 1, name = "Food", kind = "EXPENSE", parentId = null, icon = "Food", color = "#FF9800", isArchived = false, sortOrder = 0),
        )
    }

    @After fun close() = db.close()

    private suspend fun spend(id: String, paise: Long, date: String = "2026-12-05", share: Long = paise) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = "EXPENSE", amountPaise = paise, mySharePaise = share,
            date = date, time = null, accountId = "hdfc", toAccountId = null, categoryId = "cat_food",
            subcategoryId = null, note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = null,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    @Test fun alertsFireOnceEachAtEightyAndHundred() = runTest {
        repo.save("cat_food", 6_000_00, dec)
        spend("e1", 4_800_00)
        val first = repo.checkAlerts(today)
        assertEquals(listOf("Food has used 80% of its ₹6,000 budget (₹4,800 spent)"), first.map { it.text })
        assertTrue(repo.checkAlerts(today).isEmpty())
        spend("e2", 1_300_00)
        assertEquals(listOf("Food has used all of its ₹6,000 budget (₹6,100 spent)"), repo.checkAlerts(today).map { it.text })
        assertTrue(repo.checkAlerts(today).isEmpty())
        // A new month starts again.
        spend("e3", 5_000_00, date = "2027-01-03")
        assertEquals(1, repo.checkAlerts(LocalDate.of(2027, 1, 4)).size)
    }

    @Test fun onlyYourShareCounts() = runTest {
        repo.save("cat_food", 6_000_00, dec)
        spend("e1", 9_000_00, share = 3_000_00)
        assertEquals(3_000_00L, repo.observeMonth(dec).first().statuses.single().spentPaise)
    }

    @Test fun changingTheLimitLeavesLastMonth() = runTest {
        repo.save("cat_food", 6_000_00, nov)
        repo.save("cat_food", 8_000_00, dec)
        repo.save("cat_food", 7_000_00, dec) // changed again in the same month: replaces, no new row
        assertEquals(6_000_00L, repo.observeMonth(nov).first().statuses.single().limitPaise)
        assertEquals(7_000_00L, repo.observeMonth(dec).first().statuses.single().limitPaise)
        assertEquals(2, db.planningDao().budgets().size)
    }

    @Test fun raisingTheLimitDoesNotResendAlerts() = runTest {
        repo.save("cat_food", 5_000_00, nov)
        spend("e1", 4_500_00)
        assertEquals(1, repo.checkAlerts(today).size)
        repo.save("cat_food", 5_500_00, dec) // a new row this month
        spend("e2", 100_00)
        assertTrue(repo.checkAlerts(today).isEmpty())
    }

    @Test fun deletedCategoryTakesItsBudget() = runTest {
        repo.save("cat_food", 6_000_00, dec)
        db.categoryDao().upsert(
            CategoryEntity("cat_food", createdAt = 1, updatedAt = 2, isDeleted = true, deletedAt = 2, name = "Food", kind = "EXPENSE", parentId = null, icon = "Food", color = "#FF9800", isArchived = false, sortOrder = 0),
        )
        repo.checkAlerts(today)
        assertTrue(db.planningDao().budgets().isEmpty())
        assertTrue(repo.observeMonth(dec).first().statuses.isEmpty())
    }

    // Darsh, 11 Dec 2026: a budget's category can be changed after it is made.
    @Test fun aBudgetMovesToAnotherCategory() = runTest {
        db.categoryDao().upsert(
            CategoryEntity("cat_health", createdAt = 1, updatedAt = 1, name = "Health", kind = "EXPENSE", parentId = null, icon = "Health", color = "#4CAF50", isArchived = false, sortOrder = 1),
        )
        repo.save("cat_health", 40_000_00, dec)
        repo.move(from = "cat_health", to = "cat_food", amountPaise = 40_000_00, month = dec)
        val budgets = repo.observeMonth(dec).first().statuses
        assertEquals(listOf("cat_food"), budgets.map { it.categoryId })
        assertEquals(40_000_00L, budgets.single().limitPaise)
    }
}
