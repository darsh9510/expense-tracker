package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Checks from specs/v0.1/1.7-rupee-formatting.md. */
class MoneyTest {
    private val minus = "−"

    @Test fun indianGroupingInDetail() = assertEquals("₹1,23,456.50", Money.formatDetail(12345650))
    @Test fun wholeRupeesInListHavePaiseHidden() = assertEquals("₹1,000", Money.formatList(100000))
    @Test fun wholeRupeesInDetailShowPaise() = assertEquals("₹1,000.00", Money.formatDetail(100000))
    @Test fun nonWholeAmountsInListShowPaise() = assertEquals("₹12.50", Money.formatList(1250))
    @Test fun negativeHasMinusBeforeSymbol() = assertEquals("${minus}₹250", Money.formatList(-25000))
    @Test fun zero() = assertEquals("₹0", Money.formatList(0))
    @Test fun smallAmountsHaveNoGrouping() = assertEquals("₹999", Money.formatList(99900))
    @Test fun croresGroupCorrectly() = assertEquals("₹12,34,56,789.00", Money.formatDetail(123456789_00))
    @Test fun largestAmountFormats() = assertEquals("₹9,99,99,99,999.99", Money.formatDetail(Money.MAX_PAISE))

    @Test fun parsesGroupedInput() = assertEquals(12345650L, Money.parse("1,23,456.5"))
    @Test fun parsesSymbolAndSpaces() = assertEquals(50000L, Money.parse(" ₹ 500 "))
    @Test fun parsesLeadingDot() = assertEquals(50L, Money.parse(".5"))
    @Test fun parsesTwoDecimals() = assertEquals(1299L, Money.parse("12.99"))
    @Test fun refusesThreeDecimals() = assertNull(Money.parse("12.345"))
    @Test fun refusesText() = assertNull(Money.parse("12a"))
    @Test fun refusesEmpty() = assertNull(Money.parse(""))
    @Test fun refusesNegative() = assertNull(Money.parse("-5"))
    @Test fun refusesTwoDots() = assertNull(Money.parse("1.2.3"))
    @Test fun refusesTooLarge() = assertNull(Money.parse("10000000000"))
    @Test fun acceptsLargest() = assertEquals(Money.MAX_PAISE, Money.parse("9999999999.99"))

    @Test fun shortLakh() = assertEquals("₹1.2L", Money.formatShort(1_20_000_00))
    @Test fun shortWholeLakh() = assertEquals("₹1L", Money.formatShort(1_00_000_00))
    @Test fun shortCrore() = assertEquals("₹3.4Cr", Money.formatShort(3_40_00_000_00))
    @Test fun shortRoundsUpIntoCrore() = assertEquals("₹1Cr", Money.formatShort(99_99_000_00))
    @Test fun shortBelowLakhIsNormal() = assertEquals("₹45,600", Money.formatShort(45_600_00))
    @Test fun shortNegative() = assertEquals("${minus}₹1.2L", Money.formatShort(-1_20_000_00))

    @Test fun sumNeverDrifts() {
        val amounts = List(10_000) { 10L } // ten thousand ₹0.10 entries
        assertEquals("₹1,000.00", Money.formatDetail(amounts.sum()))
    }

    // Spec 9.6: TalkBack reads amounts as words, not "rupee sign two five zero point five zero".
    @Test fun amountsAreReadAsRupeesAndPaise() {
        assertEquals("250 rupees 50 paise", Money.spoken(250_50))
        assertEquals("250 rupees", Money.spoken(250_00))
        assertEquals("1 rupee", Money.spoken(1_00))
        assertEquals("1 paisa", Money.spoken(1))
        assertEquals("0 rupees", Money.spoken(0))
        assertEquals("minus 1,08,942 rupees 50 paise", Money.spoken(-1_08_942_50))
    }
}
