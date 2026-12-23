package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.ReportFilter
import com.darsh.expensetracker.feature.reports.domain.ReportFilter.Pick
import org.junit.Assert.assertEquals
import org.junit.Test

/** Issue 192: the filter sheet shows main categories; subcategories narrow one down. */
class FilterPickTest {
    private val subs = listOf("groceries", "eating_out")

    @Test fun tappingAMainCategoryPicksAllOfIt() {
        val f = ReportFilter().tapTop("food", subs)
        assertEquals(setOf("food"), f.categories)
        assertEquals(Pick.ALL, f.pickOf("food", subs))
    }

    @Test fun aSubcategoryNarrowsItsMainCategory() {
        val f = ReportFilter().tapTop("food", subs).tapSub("food", "groceries")
        assertEquals(setOf("groceries"), f.categories)
        assertEquals(Pick.SOME, f.pickOf("food", subs))
    }

    @Test fun untappingTheLastSubcategoryLeavesNothing() {
        val f = ReportFilter(categories = setOf("groceries")).tapSub("food", "groceries")
        assertEquals(Pick.NONE, f.pickOf("food", subs))
        assertEquals(emptySet<String>(), f.categories)
    }

    @Test fun tappingAPartlyPickedCategoryClearsIt() {
        val f = ReportFilter(categories = setOf("groceries", "eating_out", "bills")).tapTop("food", subs)
        assertEquals(setOf("bills"), f.categories)
    }

    @Test fun summaryLine() {
        assertEquals("All", ReportFilter.summary(emptyList(), "All"))
        assertEquals("Food, Bills", ReportFilter.summary(listOf("Food", "Bills"), "All"))
        assertEquals("Food, Bills and 2 more", ReportFilter.summary(listOf("Food", "Bills", "Rent", "Fun"), "All"))
    }
}
