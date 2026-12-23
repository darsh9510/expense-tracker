package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import com.darsh.expensetracker.feature.reports.domain.YearReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 18.5: your year in review. */
class YearReviewTest {
    private var n = 0
    private val cats = mapOf(
        "food" to CategoryInfo("food", "Food", "food", "#ff0000", null),
        "rent" to CategoryInfo("rent", "Rent", "home", "#00ff00", null),
        "fees" to CategoryInfo("fees", "Fees", "bank", "#0000ff", null),
    )
    private fun e(paise: Long, date: String, cat: String = "food", type: String = "EXPENSE", tags: Set<String> = emptySet()) =
        ReportEntry("e${n++}", type, paise, paise, date, date, null, cat, null, "a", null, null, tagIds = tags)

    private val today = LocalDate.of(2027, 1, 10)

    private fun year(): List<ReportEntry> = buildList {
        add(e(50_000_00, "2026-01-01", type = "INCOME"))
        add(e(50_000_00, "2026-02-01", type = "INCOME"))
        add(e(20_000_00, "2026-01-05", "rent"))
        add(e(20_000_00, "2026-02-05", "rent"))
        (1..8).forEach { add(e(1_000_00, "2026-01-%02d".format(10 + it))) }
        add(e(500_00, "2026-02-20", "fees", tags = setOf("bank")))
        add(e(9_999_00, "2025-12-31")) // last year: left out
    }

    @Test fun totalsMatchTheYearReport() {
        val pages = YearReview.pages(2026, year(), cats, today, LocalDate.of(2025, 12, 31), bankChargeTagId = "bank")
        val inYear = ReportMath.inPeriod(year(), YearReview.period(2026))
        assertEquals("Spent " + com.darsh.expensetracker.core.common.Money.formatList(ReportMath.spent(inYear)), pages.first().big)
        assertEquals("Spent ₹48,500", pages.first().big)
        assertEquals(listOf("totals", "categories", "months", "days", "kept", "charges"), pages.map { it.key })
        assertEquals("You kept 52% of what you earned", pages.first { it.key == "kept" }.lines.single())
        assertEquals("Rent", pages.first { it.key == "categories" }.big)
        assertEquals("January", pages.first { it.key == "months" }.big)
    }

    @Test fun pagesWithNothingAreLeftOut() {
        val few = listOf(e(500_00, "2026-03-01"), e(700_00, "2026-03-02"))
        assertEquals(listOf("totals", "kept"), YearReview.pages(2026, few, cats, today, LocalDate.of(2026, 3, 1)).map { it.key })
        assertEquals("No income was added this year", YearReview.pages(2026, few, cats, today, null).last().lines.single())
        assertTrue(YearReview.pages(2026, emptyList(), cats, today, null).isEmpty())
    }

    @Test fun homeLineOnlyInJanuaryUntilClosed() {
        assertTrue(YearReview.showHomeLine(today, hiddenYear = null, hasEntriesLastYear = true))
        assertFalse(YearReview.showHomeLine(today, hiddenYear = 2026, hasEntriesLastYear = true))
        assertTrue(YearReview.showHomeLine(LocalDate.of(2028, 1, 3), hiddenYear = 2026, hasEntriesLastYear = true))
        assertFalse(YearReview.showHomeLine(LocalDate.of(2027, 2, 1), hiddenYear = null, hasEntriesLastYear = true))
        assertFalse(YearReview.showHomeLine(today, hiddenYear = null, hasEntriesLastYear = false))
        assertEquals("Your 2026 in review is ready", YearReview.homeLine(today))
    }

    @Test fun theYearSoFar() {
        assertEquals("Your 2027 so far", YearReview.title(2027, today))
        assertEquals("Your 2026 in review", YearReview.title(2026, today))
    }
}
