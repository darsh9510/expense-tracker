package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.feature.planning.domain.Tax80C
import com.darsh.expensetracker.feature.planning.domain.TaxItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** The checks of spec 6.8 that need no phone. */
class Tax80CTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun ppfAndElssAddUp() {
        val items = listOf(TaxItem("a", false, "PPF", d("2026-06-01"), 50_000_00), TaxItem("b", true, "ELSS", d("2026-07-01"), 12_000_00))
        assertEquals(62_000_00L, Tax80C.total(items))
        assertEquals("₹62,000 of ₹1,50,000, ₹88,000 left", Tax80C.summary(Tax80C.total(items)))
    }

    @Test fun yearRunsAprilToMarch() {
        assertEquals(d("2025-04-01") to d("2026-03-31"), Tax80C.yearOf(d("2026-03-31")))
        assertEquals(d("2026-04-01") to d("2027-03-31"), Tax80C.yearOf(d("2026-04-01")))
        assertEquals("FY 2026-27", Tax80C.yearLabel(d("2026-12-05")))
    }

    @Test fun overTheLimit() {
        assertEquals("Limit reached: ₹1,60,000 of ₹1,50,000, ₹10,000 over", Tax80C.summary(1_60_000_00))
        assertEquals(1f, Tax80C.fraction(1_60_000_00))
    }
}
