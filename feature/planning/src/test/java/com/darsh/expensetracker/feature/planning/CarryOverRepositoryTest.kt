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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.YearMonth

/** Spec 14.2 checks with a real database: the switch is saved per month, and the carry is worked out from last month. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CarryOverRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: BudgetRepository
    private val nov = YearMonth.of(2026, 11)
    private val dec = YearMonth.of(2026, 12)

    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = BudgetRepository(db)
        db.categoryDao().upsert(
            CategoryEntity("cat_food", createdAt = 1, updatedAt = 1, name = "Food", kind = "EXPENSE", parentId = null, icon = "Food", color = "#FF9800", isArchived = false, sortOrder = 0),
        )
    }

    @After fun close() = db.close()

    private suspend fun spend(id: String, paise: Long, date: String, type: String = "EXPENSE", refundOf: String? = null) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = type, amountPaise = paise, mySharePaise = paise,
            date = date, time = null, accountId = "hdfc", toAccountId = null, categoryId = "cat_food",
            subcategoryId = null, note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = refundOf,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    @Test fun lastMonthsUnderspendCarriesIn() = runTest {
        repo.save("cat_food", 5_000_00, nov, carryOver = true)
        spend("e1", 3_800_00, "2026-11-10")
        spend("e2", 1_000_00, "2026-12-02")
        val s = repo.observeMonth(dec).first().statuses.single()
        assertEquals(6_200_00L, s.limitPaise)
        assertEquals(1_000_00L, s.spentPaise)
        // Only this month's entries are listed.
        assertEquals(listOf("e2"), repo.observeMonth(dec).first().entries.map { it.id })
    }

    @Test fun aLaterRefundChangesTheCarry() = runTest {
        repo.save("cat_food", 5_000_00, nov, carryOver = true)
        spend("e1", 5_800_00, "2026-11-10")
        assertEquals(4_200_00L, repo.observeMonth(dec).first().statuses.single().limitPaise)
        spend("r1", 1_000_00, "2026-12-03", type = "REFUND", refundOf = "e1")
        assertEquals(5_200_00L, repo.observeMonth(dec).first().statuses.single().limitPaise)
    }

    @Test fun turningOffChangesOnlyThisMonth() = runTest {
        repo.save("cat_food", 5_000_00, nov, carryOver = true)
        spend("e1", 3_800_00, "2026-11-10")
        repo.save("cat_food", 5_000_00, dec, carryOver = false)
        assertEquals(5_000_00L, repo.observeMonth(dec).first().statuses.single().limitPaise)
        assertEquals(true, repo.observeMonth(nov).first().statuses.single().carryOver)
    }

    @Test fun changingTheAmountKeepsTheSwitch() = runTest {
        repo.save("cat_food", 5_000_00, nov, carryOver = true)
        repo.save("cat_food", 6_000_00, dec) // switch not given: stays on
        val s = repo.observeMonth(dec).first().statuses.single()
        assertEquals(true, s.carryOver)
        assertEquals(6_000_00L, s.plainPaise)
        assertEquals(5_000_00L, s.carryPaise)
    }
}
