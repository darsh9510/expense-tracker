package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules
import com.darsh.expensetracker.feature.transactions.domain.StarterCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks from specs/v0.2/2.2-categories.md that need no database. */
class CategoryRulesTest {

    private fun item(id: String, name: String, parent: String? = null, kind: CategoryKind = CategoryKind.EXPENSE,
                     archived: Boolean = false, entries: Int = 0, order: Int = 0) =
        CategoryItem(id, name, kind, parent, "Category", "#000000", archived, order, entries)

    @Test fun starterSetHasEveryCategoryFromTheSpec() {
        val names = StarterCategories.all.associate { it.name to it.subcategories.map { s -> s.second } }
        assertEquals(listOf("Groceries", "Eating out", "Snacks"), names["Food"])
        assertEquals(listOf("Fuel", "Metro and bus", "Cab and auto", "Parking"), names["Transport"])
        assertEquals(listOf("Clothes", "Electronics", "Home"), names["Shopping"])
        assertEquals(listOf("Mobile", "Internet", "Electricity", "Rent"), names["Bills"])
        assertEquals(listOf("Medicines", "Doctor"), names["Health"])
        assertEquals(listOf("Movies", "Subscriptions", "Outings"), names["Entertainment"])
        listOf("Education", "Personal care", "Gifts", "Travel", "Other").forEach { assertEquals(emptyList<String>(), names[it]) }
        val income = StarterCategories.all.filter { it.kind == CategoryKind.INCOME }.map { it.name }
        assertEquals(listOf("Salary", "Allowance from dad", "Interest", "Cashback and rewards", "Other income"), income)
    }

    @Test fun starterIdsAreUnique() {
        val ids = StarterCategories.all.flatMap { listOf(it.id) + it.subcategories.map { s -> s.first } }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(16 + 19, ids.size)
    }

    @Test fun sameNameUnderTheSameParentIsRefusedCaseIgnored() {
        val food = listOf(item("g", "Groceries", parent = "food"))
        assertNotNull(CategoryRules.nameError("groceries ", food))
        assertNull(CategoryRules.nameError("Groceries", emptyList())) // under Shopping: no siblings called that
        assertNull(CategoryRules.nameError("Groceries", food, exceptId = "g")) // renaming itself
        assertNotNull(CategoryRules.nameError("   ", emptyList()))
    }

    @Test fun onlyTwoLevels() {
        assertTrue(CategoryRules.canHoldSubcategories(item("food", "Food")))
        assertFalse(CategoryRules.canHoldSubcategories(item("g", "Groceries", parent = "food")))
    }

    @Test fun subcategoryMovesOnlyToOtherTopLevelCategoriesOfTheSameKind() {
        val all = listOf(
            item("food", "Food"), item("shop", "Shopping"), item("old", "Old", archived = true),
            item("salary", "Salary", kind = CategoryKind.INCOME), item("g", "Groceries", parent = "food"),
        )
        assertEquals(listOf("shop"), CategoryRules.moveTargets(all.last(), all).map { it.id })
        assertEquals(emptyList<CategoryItem>(), CategoryRules.moveTargets(all.first(), all))
    }

    @Test fun salaryAndAllowanceCanNeverBeDeleted() {
        val salary = item(StarterCategories.SALARY_ID, "Salary", kind = CategoryKind.INCOME)
        val allowance = item(StarterCategories.ALLOWANCE_ID, "Pocket money", kind = CategoryKind.INCOME)
        assertFalse(CategoryRules.canDelete(salary, listOf(salary)))
        assertFalse(CategoryRules.canDelete(allowance, listOf(allowance)))
        val empty = item("x", "Unused")
        assertTrue(CategoryRules.canDelete(empty, listOf(empty)))
        assertFalse(CategoryRules.canDelete(item("y", "Used", entries = 1), emptyList()))
        val parent = item("p", "Parent")
        assertFalse(CategoryRules.canDelete(parent, listOf(parent, item("c", "Child", parent = "p"))))
    }

    @Test fun archivedCategoriesDisappearFromPickers() {
        val all = listOf(
            item("food", "Food"), item("g", "Groceries", parent = "food"), item("s", "Snacks", parent = "food", archived = true),
            item("old", "Old", archived = true), item("oldsub", "Old sub", parent = "old"),
        )
        val picker = CategoryRules.tree(all, CategoryKind.EXPENSE, forPicker = true)
        assertEquals(listOf("food"), picker.map { it.category.id })
        assertEquals(listOf("g"), picker.single().subcategories.map { it.id })
        val manage = CategoryRules.tree(all, CategoryKind.EXPENSE, forPicker = false)
        assertEquals(listOf("food", "old"), manage.map { it.category.id })
    }

    @Test fun reorderSwapsNeighbours() {
        assertEquals(listOf("b", "a", "c"), CategoryRules.move(listOf("a", "b", "c"), "b", up = true))
        assertEquals(listOf("a", "b", "c"), CategoryRules.move(listOf("a", "b", "c"), "a", up = true))
    }
}
