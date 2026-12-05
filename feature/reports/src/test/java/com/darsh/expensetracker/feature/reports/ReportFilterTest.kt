package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportFilter
import com.darsh.expensetracker.feature.reports.domain.ReportFilter.Kind
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 5.8 checks. */
class ReportFilterTest {
    private var n = 0
    private fun e(paise: Long, cat: String, account: String, sub: String? = null, tags: Set<String> = emptySet(), people: Set<String> = emptySet(), share: Long = paise) =
        ReportEntry("e${n++}", "EXPENSE", paise, share, "2026-12-03", "2026-12-03", null, cat, sub, account, null, null, tags, people)

    private val entries = listOf(
        e(500_00, "food", "hdfc", sub = "groceries", tags = setOf("goa")),
        e(200_00, "food", "cash"),
        e(1_000_00, "travel", "hdfc", tags = setOf("goa")),
        e(1_200_00, "food", "upi", people = setOf("rahul"), share = 400_00),
    )

    private fun spent(f: ReportFilter) = ReportMath.spent(f.apply(entries))

    @Test fun acrossListsAllMustMatch() =
        assertEquals(500_00L, spent(ReportFilter().toggle(Kind.CATEGORY, "food").toggle(Kind.ACCOUNT, "hdfc")))

    @Test fun withinAListAnyMatches() =
        assertEquals(1_700_00L, spent(ReportFilter(categories = setOf("food", "travel"), accounts = setOf("hdfc", "cash"))))

    @Test fun personFilterCountsYourShare() = assertEquals(400_00L, spent(ReportFilter(people = setOf("rahul"))))

    @Test fun subcategoryMatchesOnlyItself() = assertEquals(500_00L, spent(ReportFilter(categories = setOf("groceries"))))

    @Test fun tagFilter() = assertEquals(1_500_00L, spent(ReportFilter(tags = setOf("goa"))))

    @Test fun nothingMatches() = assertTrue(ReportFilter(people = setOf("priya")).apply(entries).isEmpty())

    @Test fun toggleTwiceClears() = assertTrue(ReportFilter().toggle(Kind.TAG, "goa").toggle(Kind.TAG, "goa").isEmpty)
}
