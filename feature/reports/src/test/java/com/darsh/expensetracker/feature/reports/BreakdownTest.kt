package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.Breakdown
import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Specs 5.2, 5.3 and 5.4 checks. */
class BreakdownTest {
    private fun d(s: String) = LocalDate.parse(s)
    private var n = 0
    private fun e(
        type: String, paise: Long, cat: String? = "food", sub: String? = null, date: String = "2026-12-03",
        share: Long = paise, refundOf: String? = null, id: String = "e${n++}",
    ) = ReportEntry(id, type, paise, share, date, date, refundOf, cat, sub, "hdfc", null, null)

    private val cats = listOf(
        CategoryInfo("food", "Food", "Food", "#EF6C00", null),
        CategoryInfo("groceries", "Groceries", "Food", "#EF6C00", "food"),
        CategoryInfo("transport", "Transport", "Transport", "#1565C0", null),
        CategoryInfo("salary", "Salary", "Salary", "#2E7D32", null),
    ).associateBy { it.id }

    @Test fun shareOfEachCategory() {
        val now = listOf(e("EXPENSE", 600_00), e("EXPENSE", 400_00, cat = "transport"))
        val lines = Breakdown.lines(now, emptyList(), cats)
        assertEquals(listOf("Food" to 60, "Transport" to 40), lines.map { it.name to it.percent })
        assertEquals(ReportMath.spent(now), lines.sumOf { it.paise })
    }

    @Test fun subcategoriesWithNoSubcategoryLine() {
        val now = listOf(e("EXPENSE", 400_00, sub = "groceries"), e("EXPENSE", 200_00), e("EXPENSE", 300_00, cat = "transport"))
        val lines = Breakdown.lines(now, emptyList(), cats, parentId = "food")
        assertEquals(listOf("Groceries" to 400_00L, "No subcategory" to 200_00L), lines.map { it.name to it.paise })
    }

    @Test fun changeFromBefore() {
        val lines = Breakdown.lines(listOf(e("EXPENSE", 600_00)), listOf(e("EXPENSE", 100_00, date = "2026-11-03")), cats)
        assertEquals(500_00L, lines.single().changePaise)
    }

    @Test fun refundsLowerTheirCategoryButNeverBelowZero() {
        val now = listOf(e("EXPENSE", 300_00, id = "x"), e("REFUND", 500_00, refundOf = "x"), e("EXPENSE", 100_00, cat = "transport"))
        assertEquals(listOf("Transport"), Breakdown.lines(now, emptyList(), cats).map { it.name })
    }

    @Test fun incomeByCategory() {
        val now = listOf(e("INCOME", 50_000_00, cat = "salary"), e("EXPENSE", 100_00))
        assertEquals(listOf("Salary" to 100), Breakdown.lines(now, emptyList(), cats, income = true).map { it.name to it.percent })
    }

    @Test fun smallCategoriesGroupedAsOthersInTheChartOnly() {
        val many = cats + listOf("a", "b").associateWith { CategoryInfo(it, it.uppercase(), "Category", "#000000", null) }
        val now = listOf(e("EXPENSE", 960_00), e("EXPENSE", 20_00, cat = "a"), e("EXPENSE", 20_00, cat = "b"))
        val lines = Breakdown.lines(now, emptyList(), many)
        assertEquals(3, lines.size)
        val slices = Breakdown.chartSlices(lines)
        assertEquals(listOf("Food", "Other"), slices.map { it.name })
        assertEquals(40_00L, slices.last().paise)
    }

    @Test fun slicesUnderFivePercentAreGroupedAsOther() {
        val many = cats + listOf("a", "b", "c").associateWith { CategoryInfo(it, it.uppercase(), "Category", "#000000", null) }
        // 4% and 4.5% go to Other; 6% keeps its own slice.
        val now = listOf(e("EXPENSE", 855_00), e("EXPENSE", 60_00, cat = "a"), e("EXPENSE", 40_00, cat = "b"), e("EXPENSE", 45_00, cat = "c"))
        val slices = Breakdown.chartSlices(Breakdown.lines(now, emptyList(), many))
        assertEquals(listOf("Food", "A", "Other"), slices.map { it.name })
        assertEquals(85_00L, slices.last().paise)
    }

    @Test fun labelPercentsAddUpToAHundredWithRoundingOnTheBiggest() {
        val p = Breakdown.labelPercents(listOf(333L, 333L, 334L))
        assertEquals(100, p.sum())
        assertEquals(listOf(33, 33, 34), p)
        val q = Breakdown.labelPercents(listOf(6_000L, 1_950L, 2_050L))
        assertEquals(100, q.sum())
        assertEquals(listOf(61, 19, 20), q)
        assertEquals(listOf(0, 0), Breakdown.labelPercents(listOf(0L, 0L)))
    }

    @Test fun sliceLabelsAreShort() {
        assertEquals("Food 32%", Breakdown.sliceLabel("Food", 32))
        assertEquals("Entertainme… 7%", Breakdown.sliceLabel("Entertainment", 7))
    }

    @Test fun trendBarsAndAverage() {
        val dec = Period.of(PeriodKind.MONTH, d("2026-12-05"))
        val bars = Breakdown.trendPeriods(dec)
        assertEquals(6, bars.size)
        assertEquals(d("2026-07-01"), bars.first().start)
        val entries = listOf(e("EXPENSE", 1_000_00, date = "2026-10-10"), e("EXPENSE", 2_000_00, date = "2026-11-10"), e("EXPENSE", 3_000_00, date = "2026-12-03"))
        val trend = Breakdown.trend(entries, bars, firstEntry = d("2026-10-10"), today = d("2026-12-05"))
        assertEquals(listOf(null, null, null, 1_000_00L, 2_000_00L, 3_000_00L), trend.map { it.paise })
        assertEquals(2_000_00L, Breakdown.average(trend))
        assertTrue(trend.last().isCurrent)
    }

    @Test fun trendOfOneCategory() {
        val dec = Period.of(PeriodKind.MONTH, d("2026-12-05"))
        val entries = listOf(e("EXPENSE", 1_000_00), e("EXPENSE", 500_00, cat = "transport"))
        val trend = Breakdown.trend(entries, Breakdown.trendPeriods(dec), d("2026-01-01"), d("2026-12-05"), categoryId = "food")
        assertEquals(1_000_00L, trend.last().paise)
    }

    @Test fun customTrendSteps() {
        val ten = Period.custom(d("2026-12-01"), d("2026-12-10")).getOrThrow()
        assertEquals(10, Breakdown.trendPeriods(ten).size)
        val twoMonths = Period.custom(d("2026-10-15"), d("2026-12-10")).getOrThrow()
        val weeks = Breakdown.trendPeriods(twoMonths)
        assertEquals(d("2026-10-15"), weeks.first().start)
        assertEquals(d("2026-12-10"), weeks.last().end)
        assertEquals(PeriodKind.WEEK, weeks[1].kind)
        val year = Period.custom(d("2026-01-01"), d("2026-12-31")).getOrThrow()
        assertEquals(12, Breakdown.trendPeriods(year).size)
        assertNull(Breakdown.average(emptyList()))
    }

    @Test fun topSpendsAfterRefundsAndByYourShare() {
        val entries = (1..12).map { e("EXPENSE", it * 100_00L, date = "2026-12-%02d".format(it)) } +
            e("EXPENSE", 2_000_00, id = "big") + e("REFUND", 500_00, refundOf = "big") + e("EXPENSE", 3_000_00, share = 1_000_00)
        val top = Breakdown.topSpends(entries, 10)
        assertEquals(10, top.size)
        assertEquals(1_500_00L, top.first().netPaise)
        assertEquals("big", top.first().entry.id)
        assertEquals(1_200_00L, top[1].netPaise)
    }

    @Test fun equalSpendsNewerFirst() {
        val top = Breakdown.topSpends(listOf(e("EXPENSE", 100_00, date = "2026-12-01", id = "old"), e("EXPENSE", 100_00, date = "2026-12-04", id = "new")))
        assertEquals(listOf("new", "old"), top.map { it.entry.id })
    }
}

/** Spec 5.6's short money format, used by the charts too. */
class ReportFormatTest {
    @Test fun compact() {
        assertEquals("₹840", com.darsh.expensetracker.feature.reports.domain.ReportFormat.compact(840_00))
        assertEquals("₹1.3k", com.darsh.expensetracker.feature.reports.domain.ReportFormat.compact(1_250_00))
        assertEquals("₹1.3L", com.darsh.expensetracker.feature.reports.domain.ReportFormat.compact(1_25_000_00))
        assertEquals("₹1L", com.darsh.expensetracker.feature.reports.domain.ReportFormat.compact(99_999_00))
        assertEquals("₹2Cr", com.darsh.expensetracker.feature.reports.domain.ReportFormat.compact(2_00_00_000_00))
    }
}
