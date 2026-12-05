package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.Breakdown
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.Savings
import com.darsh.expensetracker.feature.reports.domain.SavingsTrend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Spec 5.5 checks. */
class SavingsTest {
    @Test fun thirtyPercentSaved() {
        val s = Savings(50_000_00, 35_000_00)
        assertEquals(15_000_00L, s.savedPaise)
        assertEquals("30.0%", s.rateText)
    }

    @Test fun noIncomeHasNoRate() {
        assertNull(Savings(0, 1_000_00).rateTenths)
        assertEquals("–", Savings(0, 1_000_00).rateText)
    }

    @Test fun spentMoreThanEarned() {
        val s = Savings(20_000_00, 25_000_00)
        assertEquals(-5_000_00L, s.savedPaise)
        assertEquals("-25.0%", s.rateText)
    }

    @Test fun rateRoundedToOneDecimal() = assertEquals("33.3%", Savings(3_000_00, 2_000_00).rateText)

    @Test fun barsPerPeriod() {
        fun e(type: String, paise: Long, date: String) = ReportEntry(date + type, type, paise, paise, date, date, null, "c", null, "a", null, null)
        val dec = Period.of(PeriodKind.MONTH, LocalDate.of(2026, 12, 5))
        val entries = listOf(e("INCOME", 50_000_00, "2026-11-01"), e("EXPENSE", 40_000_00, "2026-11-05"), e("INCOME", 50_000_00, "2026-12-01"))
        val bars = SavingsTrend.bars(entries, Breakdown.trendPeriods(dec), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 5))
        assertEquals(listOf(null, null, null, null, "20.0%", "100.0%"), bars.map { it.savings?.rateText })
    }
}
