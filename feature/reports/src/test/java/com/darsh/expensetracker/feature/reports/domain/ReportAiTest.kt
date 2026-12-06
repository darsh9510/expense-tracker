package com.darsh.expensetracker.feature.reports.domain

import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummaryKind
import com.darsh.expensetracker.core.common.AiSummaryText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 8.2: the Reports numbers as AI tables. Only totals, and the same totals as the Reports tab. */
class ReportAiTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val nov = AiScope(
        AiSummaryKind.REPORT, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
        LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), today, "November 2026", "October",
    )
    private val cats = mapOf(
        "food" to CategoryInfo("food", "Food", "Food", "#f00", null),
        "delivery" to CategoryInfo("delivery", "Delivery", "Food", "#f00", "food"),
        "travel" to CategoryInfo("travel", "Travel", "Travel", "#0f0", null),
        "salary" to CategoryInfo("salary", "Salary", "Salary", "#00f", null),
    )
    private val names = ReportAi.Names(cats, mapOf("hdfc" to "HDFC Savings", "cash" to "Cash"), mapOf("t1" to "office"))

    private var n = 0
    private fun e(type: String, paise: Long, date: String, cat: String?, sub: String? = null, share: Long = paise, refundOf: String? = null, account: String = "hdfc", tags: Set<String> = emptySet(), note: String? = "secret note ${n}") =
        ReportEntry("e${n++}", type, paise, share, date, date, refundOf, cat, sub, account, null, note, tags)

    private val entries = listOf(
        e("EXPENSE", 1_000_00, "2026-11-03", "food", "delivery", tags = setOf("t1")),
        e("EXPENSE", 600_00, "2026-11-10", "food", share = 300_00, account = "cash"),
        e("EXPENSE", 5_000_00, "2026-11-20", "travel"),
        e("REFUND", 1_000_00, "2026-11-21", "travel", refundOf = "e2"),
        e("REFUND", 50_00, "2026-11-22", null),
        e("INCOME", 80_000_00, "2026-11-01", "salary"),
        e("TRANSFER", 9_999_00, "2026-11-05", null),
        e("EXPENSE", 2_000_00, "2026-10-15", "food"),
        e("INCOME", 80_000_00, "2026-10-01", "salary"),
    )

    private fun text(scope: AiScope = nov) = AiSummaryText.render(scope, ReportAi.reportTables(scope, entries, names))

    @Test fun notesNeverAppear() {
        assertFalse(text().contains("secret"))
        assertFalse(AiSummaryText.render(AiScope.chat(today), ReportAi.chatTables(AiScope.chat(today), entries, names)).contains("secret"))
    }

    @Test fun totalsMatchTheReportsTab() {
        val now = entries.filter { it.day in nov.start..nov.end }
        val spent = ReportMath.spent(now)
        val income = ReportMath.income(now)
        assertEquals(5_300_00L, spent) // 1,000 + your share 300 + 5,000 - 1,000 refund
        assertEquals(80_050_00L, income) // salary + cashback
        val t = text()
        assertTrue(t.contains("| Spent | ₹5,300 | ₹2,000 | ₹3,300 |"))
        assertTrue(t.contains("| Income | ₹80,050 | ₹80,000 | ₹50 |"))
        assertTrue(t.contains("| Saved (income - spent) | ₹74,750 | ₹78,000 | -₹3,250 |"))
    }

    @Test fun categoriesSubcategoriesAccountsAndTags() {
        val t = text()
        assertTrue(t, t.contains("| Travel | ₹4,000 | 1 | ₹0 | ₹4,000 |"))
        assertTrue(t, t.contains("| Food | ₹1,300 | 2 | ₹2,000 | -₹700 |"))
        assertTrue(t, t.contains("| TOTAL | ₹5,300 | 3 | ₹2,000 | ₹3,300 |"))
        assertTrue(t, t.contains("| Food > Delivery | ₹1,000 | ₹1,000 |"))
        assertTrue(t, t.contains("| HDFC Savings | ₹5,000 |"))
        assertTrue(t, t.contains("| Cash | ₹300 |"))
        assertTrue(t, t.contains("| office | ₹1,000 |"))
        assertFalse("transfers never count", t.contains("9,999"))
    }

    @Test fun chatHasEveryMonthAndTheirTotal() {
        val chat = AiScope.chat(today)
        val tables = ReportAi.chatTables(chat, entries, names)
        val months = tables.first { it.title == "Each month" }
        assertEquals(13, months.rows.size)
        assertEquals(listOf(7_300_00L, 1_60_050_00L, 1_52_750_00L), months.total!!.values)
        val byCat = tables.first { it.title == "Spending by category, each month" }
        assertEquals(14, byCat.columns.size) // 13 months and the total
        assertEquals("Travel", byCat.rows.first().label)
        assertEquals(4_000_00L, byCat.rows.first().values.last())
        assertTrue(byCat.rows.first { it.label == "Food" }.values.last() == 3_300_00L)
        assertTrue(months.rows.last().label.endsWith("(so far)"))
    }

    @Test fun anEmptyPeriodHasNoTables() {
        val empty = nov.copy(start = LocalDate.of(2020, 1, 1), end = LocalDate.of(2020, 1, 31), previousStart = LocalDate.of(2019, 12, 1), previousEnd = LocalDate.of(2019, 12, 31))
        assertEquals(emptyList<String>(), ReportAi.reportTables(empty, entries, names).map { it.title })
    }
}
