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

/** Spec 10.6: each budget chooses its own alert points. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class BudgetAlertPointsTest {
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
        db.categoryDao().upsert(CategoryEntity("cat_fun", createdAt = 1, updatedAt = 1, name = "Fun", kind = "EXPENSE", parentId = null, icon = "Category", color = "#FF9800", isArchived = false, sortOrder = 1))
    }

    @After fun close() = db.close()

    private suspend fun spend(id: String, paise: Long, cat: String = "cat_food", date: String = "2026-12-05") = db.transactionDao().upsert(
        TransactionEntity(
            id = id, createdAt = 1, updatedAt = 1, type = "EXPENSE", amountPaise = paise, mySharePaise = paise,
            date = date, time = null, accountId = "hdfc", toAccountId = null, categoryId = cat,
            subcategoryId = null, note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = null,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        ),
    )

    private fun status(spent: Long, points: List<Int>) = BudgetStatus("b1", "food", 1_000_00, spent, points)

    // ----- The rules -----

    @Test fun eachPointFiresWhenReached() {
        val at55 = Budgets.alertsToSend(listOf(status(550_00, listOf(50, 90))), emptySet(), names)
        assertEquals(listOf(50), at55.map { it.first.level })
        assertEquals("Food has used 50% of its ₹1,000 budget (₹550 spent)", at55.single().first.text)
        val at92 = Budgets.alertsToSend(listOf(status(920_00, listOf(50, 90))), setOf<Pair<String?, Int>>("food" to 50), names)
        assertEquals(listOf(90), at92.map { it.first.level })
    }

    @Test fun noAlertsSendsNothing() {
        assertTrue(Budgets.alertsToSend(listOf(status(1_200_00, emptyList())), emptySet(), names).isEmpty())
    }

    @Test fun jumpingPastSeveralSendsOnlyTheHighestAndSavesTheRest() {
        val (alert, levels) = Budgets.alertsToSend(listOf(status(800_00, listOf(50, 75, 100))), emptySet(), names).single()
        assertEquals(75, alert.level)
        assertEquals(listOf(50, 75), levels)
    }

    @Test fun pointsAreSavedAsText() {
        assertEquals(listOf(33, 50, 90, 100), Budgets.decodePoints("100,50,90,90,33,0,501,x"))
        assertEquals(emptyList<Int>(), Budgets.decodePoints(""))
        assertEquals("50,90", Budgets.encodePoints(listOf(90, 50)))
        assertEquals("Alerts at 50%, 90%, 100%", Budgets.pointsText(listOf(100, 50, 90)))
        assertEquals("No alerts", Budgets.pointsText(emptyList()))
    }

    // ----- Saved budgets -----

    @Test fun aNewBudgetStartsAtEightyAndHundred() = runTest {
        repo.save("cat_food", 1_000_00, dec)
        assertEquals(listOf(80, 100), repo.alertPoints("cat_food"))
    }

    @Test fun turningOnAPointAlreadyPassedSendsNothingButLaterOnesStillFire() = runTest {
        repo.save("cat_food", 1_000_00, dec, alertPoints = listOf(100))
        spend("e1", 700_00)
        assertTrue(repo.checkAlerts(today).isEmpty())
        repo.save("cat_food", 1_000_00, dec, alertPoints = listOf(50, 75, 100))
        assertTrue("50% was passed before it was turned on", repo.checkAlerts(today).isEmpty())
        spend("e2", 60_00)
        assertEquals(listOf("Food has used 75% of its ₹1,000 budget (₹760 spent)"), repo.checkAlerts(today).map { it.text })
    }

    @Test fun noAlertsBudgetIsQuietOverTheLimit() = runTest {
        repo.save("cat_food", 1_000_00, dec, alertPoints = emptyList())
        spend("e1", 1_200_00)
        assertTrue(repo.checkAlerts(today).isEmpty())
    }

    @Test fun aChangedLimitAndAMovedBudgetKeepTheirPoints() = runTest {
        repo.save("cat_food", 1_000_00, YearMonth.of(2026, 11), alertPoints = listOf(50, 90))
        repo.save("cat_food", 2_000_00, dec)
        assertEquals(listOf(50, 90), repo.alertPoints("cat_food"))
        assertTrue(db.planningDao().budgets().all { it.alertPoints == "50,90" })
        repo.move("cat_food", "cat_fun", 2_000_00, dec)
        assertEquals(listOf(50, 90), repo.alertPoints("cat_fun"))
        assertEquals(listOf(50, 90), repo.observeMonth(dec).first().statuses.single().alertPoints)
    }
}
