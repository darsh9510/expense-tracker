package com.darsh.expensetracker.feature.investments

import com.darsh.expensetracker.feature.investments.domain.FundMath
import com.darsh.expensetracker.feature.investments.domain.FundShare
import com.darsh.expensetracker.feature.investments.domain.SipVersion
import com.darsh.expensetracker.feature.investments.domain.Sips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** The checks of specs 6.5 and 6.6 that need no phone. */
class SipsTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun unitsFromNav() {
        // ₹3,000 at NAV ₹45.6789 buys 65.6758 units.
        assertEquals(656_758L, FundMath.units(3_000_00, 456_789))
        assertEquals("65.6758", FundMath.fourDecimals(656_758))
        // 100 units at ₹45.00 are worth ₹4,500.
        assertEquals(4_500_00L, FundMath.value(1_000_000, 450_000))
        assertEquals(125L, FundMath.gainTenths(4_000_00, 4_500_00))
        assertEquals("+12.5%", FundMath.percentText(125))
        assertEquals("−3.0%", FundMath.percentText(-30))
        assertEquals(456_789L, FundMath.parseFourDecimals("45.6789"))
        assertEquals(455_000L, FundMath.parseFourDecimals("45.5"))
        assertNull(FundMath.parseFourDecimals("45.67891"))
        assertNull(FundMath.parseFourDecimals("N.A."))
    }

    @Test fun day31IsTheLastDayOfShortMonths() {
        assertEquals(d("2027-02-28"), Sips.next(d("2027-01-31"), 31))
        assertEquals(d("2027-03-31"), Sips.next(d("2027-02-28"), 31))
        assertEquals(d("2026-12-05"), Sips.firstOnOrAfter(d("2026-12-05"), 5))
        assertEquals(d("2027-01-05"), Sips.firstOnOrAfter(d("2026-12-06"), 5))
    }

    @Test fun missedInstalmentsAreMadeOnceEach() {
        assertEquals(
            listOf(d("2026-10-05"), d("2026-11-05"), d("2026-12-05")),
            Sips.dueDates(d("2026-10-05"), 5, null, d("2026-12-07")),
        )
        assertTrue(Sips.dueDates(d("2026-12-05"), 5, null, d("2026-12-04")).isEmpty())
    }

    @Test fun endDateStopsInstalments() {
        assertEquals(listOf(d("2026-10-05")), Sips.dueDates(d("2026-10-05"), 5, d("2026-11-01"), d("2026-12-07")))
    }

    @Test fun versionOnADate() {
        val jan = SipVersion("v1", d("2026-01-01"), 5_000_00, null, listOf(FundShare("a", 5_000_00)))
        val apr = SipVersion("v2", d("2026-04-01"), 7_500_00, "Step up", listOf(FundShare("a", 4_500_00), FundShare("b", 3_000_00)))
        assertEquals(5_000_00L, Sips.versionOn(d("2026-03-05"), listOf(jan, apr))!!.totalPaise)
        assertEquals(7_500_00L, Sips.versionOn(d("2026-04-05"), listOf(jan, apr))!!.totalPaise)
        assertNull(Sips.versionOn(d("2025-12-05"), listOf(jan, apr)))
    }

    @Test fun splitMustAddUp() {
        assertNull(Sips.checkSplit(5_000_00, listOf(FundShare("a", 3_000_00), FundShare("b", 2_000_00))))
        assertEquals("The funds add up to ₹4,000, not ₹5,000", Sips.checkSplit(5_000_00, listOf(FundShare("a", 3_000_00), FundShare("b", 1_000_00))))
        assertEquals("Pick at least one fund", Sips.checkSplit(5_000_00, emptyList()))
        assertEquals("A fund is listed twice", Sips.checkSplit(5_000_00, listOf(FundShare("a", 3_000_00), FundShare("a", 2_000_00))))
    }

    @Test fun onlyAmountOrSplitChangesAddAVersion() {
        val v = SipVersion("v1", d("2026-01-01"), 5_000_00, null, listOf(FundShare("a", 3_000_00), FundShare("b", 2_000_00)))
        assertFalse(Sips.changesVersion(v, 5_000_00, listOf(FundShare("b", 2_000_00), FundShare("a", 3_000_00))))
        assertTrue(Sips.changesVersion(v, 5_000_00, listOf(FundShare("a", 2_500_00), FundShare("b", 2_500_00))))
        assertTrue(Sips.changesVersion(v, 6_000_00, listOf(FundShare("a", 4_000_00), FundShare("b", 2_000_00))))
    }
}
