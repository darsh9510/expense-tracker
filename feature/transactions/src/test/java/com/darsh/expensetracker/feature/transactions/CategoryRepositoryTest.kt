package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules
import com.darsh.expensetracker.feature.transactions.domain.StarterCategories
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Checks from specs/v0.2/2.2-categories.md, against a real (in-memory) database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class CategoryRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: CategoryRepository

    @Before
    fun open() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = CategoryRepository(db.categoryDao())
    }

    @After
    fun close() = db.close()

    private suspend fun idOf(name: String, parent: String? = null) =
        repo.observe().first().single { it.name == name && it.parentId == parent }.id

    private suspend fun entry(category: String, sub: String?): String {
        val id = java.util.UUID.randomUUID().toString()
        db.transactionDao().upsert(
            TransactionEntity(
                id = id, createdAt = 1, updatedAt = 1, type = "EXPENSE", amountPaise = 100_00,
                mySharePaise = 100_00, date = "2026-06-01", time = null, accountId = null, toAccountId = null,
                categoryId = category, subcategoryId = sub, note = null, direction = null, personId = null,
                paidByPersonId = null, refundOfId = null, recurringRuleId = null, subscriptionId = null,
                incomeSourceId = null, sipId = null,
            ),
        )
        return id
    }

    @Test fun freshInstallHasTheFullStartingSetWithSubcategoriesUnderTheirParents() = runTest {
        repo.ensureStarterSet()
        repo.ensureStarterSet() // a second launch adds nothing
        val all = repo.observe().first()
        assertEquals(34, all.size)
        StarterCategories.all.forEach { starter ->
            val parent = all.single { it.id == starter.id && it.parentId == null }
            assertEquals(starter.name, parent.name)
            assertEquals(starter.subcategories.map { it.second }.toSet(),
                all.filter { it.parentId == parent.id }.map { it.name }.toSet())
        }
    }

    @Test fun deletingEverythingDoesNotBringTheStartingSetBack() = runTest {
        repo.ensureStarterSet()
        val other = idOf("Other")
        assertTrue(repo.delete(other))
        repo.ensureStarterSet()
        assertTrue(repo.observe().first().none { it.id == other })
    }

    @Test fun groceriesTwiceUnderFoodIsRefusedButUnderShoppingIsAllowed() = runTest {
        repo.ensureStarterSet()
        val food = idOf("Food")
        val shopping = idOf("Shopping")
        assertNotNull(repo.save(null, "groceries", CategoryKind.EXPENSE, food, "Food", "#EF6C00"))
        assertNull(repo.save(null, "Groceries", CategoryKind.EXPENSE, shopping, "Shopping", "#AD1457"))
        assertEquals(2, repo.observe().first().count { it.name == "Groceries" })
    }

    @Test fun aSubcategoryCantHaveSubcategories() = runTest {
        repo.ensureStarterSet()
        val groceries = idOf("Groceries", idOf("Food"))
        assertNotNull(repo.save(null, "Vegetables", CategoryKind.EXPENSE, groceries, "Food", "#EF6C00"))
    }

    @Test fun archivedCategoriesLeavePickersButStayOnOldEntries() = runTest {
        repo.ensureStarterSet()
        val food = idOf("Food")
        val snacks = idOf("Snacks", food)
        val entryId = entry(food, snacks)
        repo.setArchived(snacks, true)
        val picker = CategoryRules.tree(repo.observe().first(), CategoryKind.EXPENSE, forPicker = true)
        assertFalse(picker.single { it.category.id == food }.subcategories.any { it.id == snacks })
        assertEquals(snacks, db.transactionDao().get(entryId)!!.subcategoryId)
        assertTrue(repo.observe().first().any { it.id == snacks && it.isArchived })
    }

    @Test fun movingASubcategoryMovesItsEntriesReportsWithIt() = runTest {
        repo.ensureStarterSet()
        val food = idOf("Food")
        val shopping = idOf("Shopping")
        val groceries = idOf("Groceries", food)
        val entryId = entry(food, groceries)
        assertNull(repo.moveSubcategory(groceries, shopping))
        val moved = db.transactionDao().get(entryId)!!
        assertEquals(shopping, moved.categoryId)
        assertEquals(groceries, moved.subcategoryId)
        assertEquals(shopping, repo.observe().first().single { it.id == groceries }.parentId)
    }

    @Test fun salaryCanBeRenamedButNotDeleted() = runTest {
        repo.ensureStarterSet()
        assertNull(repo.save(StarterCategories.SALARY_ID, "Pay", CategoryKind.INCOME, null, "Salary", "#2E7D32"))
        assertEquals("Pay", repo.observe().first().single { it.id == StarterCategories.SALARY_ID }.name)
        assertFalse(repo.delete(StarterCategories.SALARY_ID))
        assertTrue(repo.observe().first().none { it.name == "Allowance from dad" })
    }

    @Test fun reorderingSwapsWithTheNeighbour() = runTest {
        repo.ensureStarterSet()
        repo.move(idOf("Transport"), up = true)
        val top = CategoryRules.tree(repo.observe().first(), CategoryKind.EXPENSE, forPicker = false).map { it.category.name }
        assertEquals(listOf("Transport", "Food"), top.take(2))
    }

    // D-42: new categories and subcategories from inside an entry.
    @Test fun aNewCategoryAndSubcategoryFromAnEntry() = runTest {
        repo.ensureStarterSet()
        val gym = repo.create("Gym", CategoryKind.EXPENSE, parentId = null, icon = "Health", color = "#C62828").getOrThrow()
        val yoga = repo.create("Yoga", CategoryKind.EXPENSE, parentId = gym).getOrThrow()
        val all = repo.observe().first()
        assertEquals("Gym", all.single { it.id == gym }.name)
        val sub = all.single { it.id == yoga }
        assertEquals(gym, sub.parentId)
        assertEquals("Health", sub.icon)
        assertEquals("#C62828", sub.color)
        val bonus = repo.create("Bonus", CategoryKind.INCOME, parentId = null).getOrThrow()
        assertEquals(CategoryKind.INCOME, all.let { repo.observe().first() }.single { it.id == bonus }.kind)
        // The same rules as Categories: no duplicate names, no sub-subcategories.
        assertTrue(repo.create("gym", CategoryKind.EXPENSE, parentId = null).isFailure)
        assertTrue(repo.create("Mat", CategoryKind.EXPENSE, parentId = yoga).isFailure)
    }
}
