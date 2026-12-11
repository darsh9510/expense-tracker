package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.BudgetStatus
import com.darsh.expensetracker.feature.planning.domain.Budgets
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 11.2: the Budgets card on Home. */
class BudgetsHomeTest {
    private fun s(cat: String?, spent: Long, points: List<Int> = listOf(80, 100)) = BudgetStatus("b-$cat", cat, 1_000_00, spent, points)

    @Test fun allBudgetsOverallFirstThenFullest() {
        val list = Budgets.forHome(listOf(s("food", 300_00), s(null, 100_00), s("fun", 900_00)), onlyAlerting = false)
        assertEquals(listOf(null, "fun", "food"), list.map { it.categoryId })
    }

    @Test fun onlyThosePastTheirFirstAlertPoint() {
        val list = Budgets.forHome(
            listOf(s("food", 790_00), s("fun", 810_00), s("rent", 550_00, listOf(50)), s("quiet", 1_500_00, emptyList())),
            onlyAlerting = true,
        )
        assertEquals(listOf("fun", "rent"), list.map { it.categoryId })
    }
}
