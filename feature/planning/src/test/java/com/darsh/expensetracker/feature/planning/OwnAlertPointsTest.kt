package com.darsh.expensetracker.feature.planning

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.CategoryEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.BudgetStatus
import com.darsh.expensetracker.feature.planning.domain.Budgets
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Spec 11.1: alert points you type in yourself (1 to 500%, up to 10 per budget). */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class OwnAlertPointsTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: BudgetRepository
    private val dec = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 10)
    private val names = mapOf<String?, String>("food" to "Food")

    @Before fun open() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = BudgetRepository(db)
        db.categoryDao().upsert(CategoryEntity("cat_food", createdAt = 1, updatedAt = 1, name = "Food", kind = "EXPENSE", parentId = null, icon = "Food", color = "#FF9800", isArchived = false, sortOrder = 0))
    }

    @After fun close() = db.close()

    private suspend fun spend(id: String, paise: Long) = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = "EXPENSE", amountPaise = paise, mySharePaise = paise,
            date = "2026-12-05", time = null, accountId = "hdfc", toAccountId = null, categoryId = "cat_food",
            subcategoryId = null, note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = null,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    private fun status(spent: Long, points: List<Int>) = BudgetStatus("b1", "food", 1_000_00, spent, points)

    @Test fun aTypedPointFiresWhenPassed() {
        val (alert, _) = Budgets.alertsToSend(listOf(status(660_00, listOf(65, 100))), emptySet(), names).single()
        assertEquals(65, alert.level)
        assertEquals("Food has used 65% of its ₹1,000 budget (₹660 spent)", alert.text)
    }

    @Test fun overAHundredSendsOnlyTheHighest() {
        val (alert, levels) = Budgets.alertsToSend(listOf(status(1_250_00, listOf(100, 120))), emptySet(), names).single()
        assertEquals(120, alert.level)
        assertEquals("Food has used 120% of its ₹1,000 budget (₹1,250 spent)", alert.text)
        assertEquals("100% is saved as sent so it never comes later", listOf(100, 120), levels)
    }

    @Test fun onlyWholeNumbersFromOneToFiveHundred() {
        assertEquals(65, Budgets.parseOwnPoint("65"))
        assertEquals(500, Budgets.parseOwnPoint(" 500 "))
        assertEquals(1, Budgets.parseOwnPoint("1"))
        listOf("", "0", "501", "7.5", "-5", "abc", "1000").forEach { assertNull(it, Budgets.parseOwnPoint(it)) }
    }

    @Test fun addingAPointThatIsThereAddsNoSecondChip() {
        assertEquals(listOf(80, 100), Budgets.withPoint(listOf(80, 100), 80))
        assertEquals(listOf(65, 80, 100), Budgets.withPoint(listOf(80, 100), 65))
    }

    @Test fun atMostTenPoints() {
        val ten = (1..10).map { it * 10 }
        assertFalse(Budgets.canAddPoint(ten))
        assertEquals(ten, Budgets.withPoint(ten, 65))
        assertTrue(Budgets.canAddPoint(ten.drop(1)))
    }

    @Test fun chipsAreTheReadyOnesPlusTypedOnesInOrder() {
        assertEquals(listOf(50, 65, 75, 80, 90, 100, 120), Budgets.chips(on = listOf(65, 100), typed = listOf(120)))
    }

    @Test fun typedPointsAreSavedAndReadBack() = runTest {
        repo.save("cat_food", 1_000_00, dec, alertPoints = listOf(120, 65))
        assertEquals(listOf(65, 120), repo.alertPoints("cat_food"))
        assertTrue(db.planningDao().budgets().all { it.alertPoints == "65,120" })
    }

    @Test fun aTypedPointAlreadyPassedSendsNothing() = runTest {
        repo.save("cat_food", 1_000_00, dec, alertPoints = listOf(100))
        spend("e1", 700_00)
        repo.save("cat_food", 1_000_00, dec, alertPoints = listOf(65, 100, 120))
        assertTrue(repo.checkAlerts(today).isEmpty())
        spend("e2", 550_00)
        assertEquals(listOf("Food has used 120% of its ₹1,000 budget (₹1,250 spent)"), repo.checkAlerts(today).map { it.text })
    }
}
