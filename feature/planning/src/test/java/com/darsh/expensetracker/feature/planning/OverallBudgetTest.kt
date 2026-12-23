package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.BudgetStatus
import com.darsh.expensetracker.feature.planning.domain.Budgets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 18.3: the overall budget shows how much the category budgets take up. */
class OverallBudgetTest {
    private fun b(category: String?, paise: Long) = BudgetStatus("b-$category", category, paise, 0)

    @Test fun withinTheOverallBudget() {
        val s = Budgets.overallShare(listOf(b(null, 25_000_00), b("food", 10_000_00), b("fun", 8_000_00)))!!
        assertEquals("Category budgets: ₹18,000 of ₹25,000 · ₹7,000 for everything else", s.text)
        assertEquals(false, s.over)
    }

    @Test fun moreThanTheOverallBudget() {
        val s = Budgets.overallShare(listOf(b(null, 25_000_00), b("food", 20_000_00), b("fun", 7_000_00)))!!
        assertEquals("Category budgets add up to ₹27,000, ₹2,000 more than the overall ₹25,000", s.text)
        assertEquals(true, s.over)
    }

    @Test fun noOverallOrNoCategories() {
        assertNull(Budgets.overallShare(listOf(b("food", 10_000_00))))
        assertEquals("No category budgets yet", Budgets.overallShare(listOf(b(null, 25_000_00)))!!.text)
        assertEquals("Your category budgets add up to ₹18,000", Budgets.categoriesTotalText(listOf(b(null, 1), b("a", 10_000_00), b("c", 8_000_00))))
    }
}
