package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.BudgetLevel
import com.darsh.expensetracker.feature.planning.domain.BudgetLimit
import com.darsh.expensetracker.feature.planning.domain.Budgets
import com.darsh.expensetracker.feature.planning.domain.SpendEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The checks of spec 6.1 that need no phone. */
class BudgetsTest {
    private val dec = YearMonth.of(2026, 12)
    private val food = BudgetLimit("b1", "food", 600_000, "2026-11")
    private val names = mapOf<String?, String>("food" to "Food", null to "All spending")

    private fun expense(paise: Long, cat: String = "food", share: Long = paise) = SpendEntry("EXPENSE", share, null, cat)

    @Test fun eightyPercentFiresOnceWhenCrossed() {
        val before = Budgets.statuses(dec, listOf(food), listOf(expense(480_000)))
        // ₹4,800 of ₹6,000 is exactly 80%: the alert fires.
        val alerts = Budgets.alertsToSend(before, emptySet(), names)
        assertEquals(1, alerts.size)
        assertEquals(80, alerts[0].first.level)
        assertEquals("Food has used 80% of its ₹6,000 budget (₹4,800 spent)", alerts[0].first.text)
        // Already sent this month: nothing more after another entry.
        val after = Budgets.statuses(dec, listOf(food), listOf(expense(480_000), expense(10_000)))
        assertTrue(Budgets.alertsToSend(after, setOf<Pair<String?, Int>>("food" to 80), names).isEmpty())
    }

    @Test fun underEightyNoAlert() {
        val s = Budgets.statuses(dec, listOf(food), listOf(expense(470_000)))
        assertTrue(Budgets.alertsToSend(s, emptySet(), names).isEmpty())
        assertEquals(BudgetLevel.OK, s[0].level)
    }

    @Test fun hundredPercentFiresOnceAndIsRed() {
        val s = Budgets.statuses(dec, listOf(food), listOf(expense(610_000)))
        assertEquals(BudgetLevel.OVER, s[0].level)
        val alerts = Budgets.alertsToSend(s, setOf<Pair<String?, Int>>("food" to 80), names)
        assertEquals(1, alerts.size)
        assertEquals(100, alerts[0].first.level)
        assertEquals("Food has used all of its ₹6,000 budget (₹6,100 spent)", alerts[0].first.text)
        assertTrue(Budgets.alertsToSend(s, setOf<Pair<String?, Int>>("food" to 80, "food" to 100), names).isEmpty())
    }

    @Test fun jumpingPastHundredSavesBothLevels() {
        val s = Budgets.statuses(dec, listOf(food), listOf(expense(700_000)))
        val alerts = Budgets.alertsToSend(s, emptySet(), names)
        assertEquals(1, alerts.size)
        assertEquals(100, alerts[0].first.level)
        assertEquals(listOf(80, 100), alerts[0].second)
    }

    @Test fun onlyYourShareCounts() {
        val s = Budgets.statuses(dec, listOf(food), listOf(expense(300_000, share = 100_000)))
        assertEquals(100_000, s[0].spentPaise)
    }

    @Test fun linkedRefundLowersAndOtherTypesDoNot() {
        val entries = listOf(
            expense(200_000),
            SpendEntry("REFUND", 50_000, "e1", "food"),
            SpendEntry("REFUND", 10_000, null, "food"), // cashback is income
            SpendEntry("TRANSFER", 90_000, null, null),
            SpendEntry("DEBT", 90_000, null, null),
        )
        assertEquals(150_000, Budgets.statuses(dec, listOf(food), entries)[0].spentPaise)
    }

    @Test fun changingTheLimitKeepsPastMonths() {
        val rows = listOf(food, BudgetLimit("b2", "food", 800_000, "2026-12"))
        assertEquals(600_000, Budgets.limitsFor(YearMonth.of(2026, 11), rows).single().amountPaise)
        assertEquals(800_000, Budgets.limitsFor(dec, rows).single().amountPaise)
        assertTrue(Budgets.limitsFor(YearMonth.of(2026, 10), rows).isEmpty())
    }

    @Test fun limitChangeDoesNotResendAlert() {
        val rows = listOf(food, BudgetLimit("b2", "food", 500_000, "2026-12"))
        val s = Budgets.statuses(dec, rows, listOf(expense(450_000)))
        // 80% was sent earlier this month under the old row: still counts as sent for Food.
        assertTrue(Budgets.alertsToSend(s, setOf<Pair<String?, Int>>("food" to 80), names).isEmpty())
    }

    @Test fun overallBudgetCountsAllSpending() {
        val all = BudgetLimit("b3", null, 2_000_000, "2026-12")
        val s = Budgets.statuses(dec, listOf(all), listOf(expense(100_000), expense(200_000, cat = "travel")))
        assertEquals(300_000, s.single().spentPaise)
    }

    @Test fun perDayIsRoundedDownAndCountsToday() {
        val s = Budgets.statuses(dec, listOf(food), listOf(expense(456_000)))
        // ₹1,440 left over 12 days (20 to 31 December) = ₹120 a day.
        assertEquals("₹120 a day left for 12 days", Budgets.perDayText(s[0], LocalDate.of(2026, 12, 20)))
        assertEquals("₹1,440 a day left for 1 day", Budgets.perDayText(s[0], LocalDate.of(2026, 12, 31)))
        val over = Budgets.statuses(dec, listOf(food), listOf(expense(630_000)))
        assertEquals("₹300 over", Budgets.perDayText(over[0], LocalDate.of(2026, 12, 20)))
    }

    @Test fun zeroLimitRefused() {
        assertEquals(null, Budgets.parseLimit("0"))
        assertEquals(600_000L, Budgets.parseLimit("6000"))
    }

    // Darsh, 10 Dec 2026: the budget's category picker works like Add entry's: four quick chips, the chosen one always among them.
    @Test fun fourQuickCategoriesKeepTheChosenOne() {
        val ids = listOf<String?>(null, "a", "b", "c", "d", "e")
        assertEquals(listOf<String?>(null, "a", "b", "c"), Budgets.quickChoices(ids, null) { it })
        assertEquals(listOf<String?>(null, "a", "b", "e"), Budgets.quickChoices(ids, "e") { it })
        assertEquals(listOf<String?>(null, "a", "b", "c"), Budgets.quickChoices(ids, "zzz") { it })
    }
}
