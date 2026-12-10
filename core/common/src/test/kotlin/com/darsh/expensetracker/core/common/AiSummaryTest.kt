package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 8.2: the summary text, its size cap and hiding people's names. */
class AiSummaryTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val scope = AiScope(
        AiSummaryKind.REPORT, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
        LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), today, "November 2026", "October",
    )
    private val money = AiColumn("Spent")
    private val count = AiColumn("Entries", AiColumnKind.COUNT)

    private fun table(rows: Int) = AiTable(
        "Spending by category", listOf(money, count),
        (rows downTo 1).map { AiRow("Category $it", listOf(it * 100_00L, 1L)) },
        total = AiRow("", listOf((1..rows).sumOf { it * 100_00L }, rows.toLong())),
        canMerge = true,
    )

    @Test fun rendersTablesWithTotalsInRupees() {
        val text = AiSummaryText.render(scope, listOf(AiTable("Totals", listOf(money), listOf(AiRow("Spent", listOf(1_23_456_50L))), total = AiRow("", listOf(1_23_456_50L)))))
        assertTrue(text.contains("Money summary for November 2026 (2026-11-01 to 2026-11-30)."))
        assertTrue(text.contains("Compared with October (2026-10-01 to 2026-10-31)."))
        assertTrue(text.contains("## Totals"))
        assertTrue(text.contains("| Spent | ₹1,23,456.50 |"))
        assertTrue(text.contains("| TOTAL | ₹1,23,456.50 |"))
    }

    @Test fun negativeAmountsUseAPlainMinus() {
        assertEquals("-₹500", AiSummaryText.money(-500_00L))
        assertEquals("", AiSummaryText.cell(null, AiColumnKind.MONEY))
        assertEquals("12%", AiSummaryText.cell(12, AiColumnKind.PERCENT))
    }

    @Test fun aSummaryUnderTheCapIsLeftAlone() {
        val tables = listOf(table(5))
        assertEquals(AiSummaryText.render(scope, tables), AiSummaryText.fit(scope, tables))
    }

    @Test fun aSummaryOverTheCapIsCutDownAndTotalsStay() {
        val tables = listOf(table(400))
        val full = AiSummaryText.render(scope, tables)
        val max = full.length / 3
        val fitted = AiSummaryText.fit(scope, tables, max)
        assertTrue(fitted.length <= max)
        assertTrue(fitted.contains("| Other |"))
        val total = AiSummaryText.money((1..400).sumOf { it * 100_00L })
        assertTrue(fitted.contains("| TOTAL | $total | 400 |"))
        // The kept lines and Other still add up to the total.
        val sum = Regex("\\| (?:Category \\d+|Other) \\| ₹([\\d,]+) \\|").findAll(fitted).sumOf { it.groupValues[1].replace(",", "").toLong() }
        assertEquals((1..400).sumOf { it * 100L }, sum)
    }

    @Test fun mergeKeepsTheBiggestAndSumsTheRest() {
        val merged = AiSummaryText.merge(table(5), keep = 2)
        assertEquals(listOf("Category 5", "Category 4", "Other"), merged.rows.map { it.label })
        assertEquals(listOf(600_00L, 3L), merged.rows.last().values)
        // Merging again folds the old Other in.
        val again = AiSummaryText.merge(merged, keep = 1)
        assertEquals(listOf(1000_00L, 4L), again.rows.last().values)
    }

    @Test fun tablesThatCantMergeAreNeverCut() {
        val t = table(400).copy(canMerge = false)
        val fitted = AiSummaryText.fit(scope, listOf(t), 1000)
        assertFalse(fitted.contains("| Other |"))
    }

    @Test fun chatScopeIsTheLast12MonthsAndThisOne() {
        val chat = AiScope.chat(today)
        assertEquals(LocalDate.of(2025, 12, 1), chat.start)
        assertEquals(today, chat.end)
        assertEquals(13, chat.months.size)
        assertEquals(LocalDate.of(2026, 12, 1), chat.months.last())
    }

    @Test fun peoplesNamesAreHiddenAndShownAgain() {
        val aliases = PeopleAliases(listOf("Rahul", "Raj Kumar", "Raj"))
        val sent = aliases.hide("How much does rahul owe me? And Raj Kumar, and Raj? Not Rajesh.")
        assertEquals("How much does Person 1 owe me? And Person 2, and Person 3? Not Rajesh.", sent)
        assertEquals("Rahul owes you ₹500 and Raj Kumar owes ₹20.", aliases.show("Person 1 owes you ₹500 and Person 2 owes ₹20."))
    }

    @Test fun person1IsNotMistakenForPerson10() {
        val aliases = PeopleAliases((1..10).map { "Name$it" })
        assertEquals("Name10 and Name1", aliases.show("Person 10 and Person 1"))
    }

    @Test fun noPeopleChangesNothing() {
        assertEquals("Food ₹5", PeopleAliases(emptyList()).hide("Food ₹5"))
    }
}
