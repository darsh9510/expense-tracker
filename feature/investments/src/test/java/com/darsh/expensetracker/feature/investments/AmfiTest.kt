package com.darsh.expensetracker.feature.investments

import com.darsh.expensetracker.feature.investments.domain.Amfi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Spec 6.7: reading a sample of AMFI's NAV file. */
class AmfiTest {
    private val sample = """
        Scheme Code;ISIN Div Payout/ ISIN Growth;ISIN Div Reinvestment;Scheme Name;Net Asset Value;Date

        Open Ended Schemes(Equity Scheme - Large Cap Fund)

        UTI Mutual Fund

        120716;INF789F01XA0;-;UTI Nifty 50 Index Fund - Growth Option- Direct;178.4512;04-Dec-2026
        100822;INF789F01513;-;UTI Nifty 50 Index Fund - Growth Option;  165.1200;04-Dec-2026

        Parag Parikh Mutual Fund

        122639;INF879O01027;-;Parag Parikh Flexi Cap Fund - Direct Plan - Growth;92.3456;04-Dec-2026
        999999;-;-;Old Closed Fund - Growth;N.A.;01-Jan-2020
    """.trimIndent()

    @Test fun readsSchemesWithTheirFundHouse() {
        val list = Amfi.parse(sample.lineSequence())
        assertEquals(4, list.size)
        val uti = list.first { it.code == "120716" }
        assertEquals("UTI Nifty 50 Index Fund - Growth Option- Direct", uti.name)
        assertEquals("UTI Mutual Fund", uti.fundHouse)
        assertEquals(1_784_512L, uti.navX10000)
        assertEquals(LocalDate.of(2026, 12, 4), uti.navDate)
        assertEquals(1_651_200L, list.first { it.code == "100822" }.navX10000)
        assertEquals("Parag Parikh Mutual Fund", list.first { it.code == "122639" }.fundHouse)
        assertNull(list.first { it.code == "999999" }.navX10000)
    }

    @Test fun searchNeedsEveryWordAndPrefersDirectGrowth() {
        val list = Amfi.parse(sample.lineSequence())
        val found = Amfi.search(list, "nifty 50")
        assertEquals(listOf("120716", "100822"), found.map { it.code })
        assertEquals(listOf("122639"), Amfi.search(list, "parag flexi").map { it.code })
    }

    @Test(expected = IllegalStateException::class)
    fun aFileThatIsNotAmfiIsRefused() {
        Amfi.parseOrFail("<html>Service unavailable</html>".lineSequence())
    }
}
