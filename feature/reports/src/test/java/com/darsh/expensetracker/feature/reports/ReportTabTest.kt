package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.ReportTab
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 17.7: three tabs, each section of the old page on exactly one. */
class ReportTabTest {
    @Test fun threeTabsInOrder() {
        assertEquals(listOf("Spending", "Trend", "Net worth"), ReportTab.entries.map { it.label })
        assertEquals(ReportTab.SPENDING, ReportTab.FIRST)
    }

    @Test fun everySectionOnOneTab() {
        val all = ReportTab.entries.flatMap { it.sections }
        assertEquals(listOf("categories", "top spends", "trend", "income vs spending", "net worth"), all)
        assertEquals(all.size, all.toSet().size)
    }

    @Test fun anUnknownIndexOpensSpending() {
        assertEquals(ReportTab.TREND, ReportTab.at(1))
        assertEquals(ReportTab.SPENDING, ReportTab.at(7))
    }
}
