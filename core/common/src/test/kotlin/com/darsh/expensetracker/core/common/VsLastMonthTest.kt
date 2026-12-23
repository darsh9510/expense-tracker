package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Spec 13.4: compared with last month so far. */
class VsLastMonthTest {

    @Test fun onThe12thItComparesTheFirst12Days() {
        assertEquals(LocalDate.of(2027, 2, 1) to LocalDate.of(2027, 2, 12), VsLastMonth.lastMonthRange(LocalDate.of(2027, 3, 12)))
    }

    @Test fun onThe31stItUsesAllOfAShorterMonth() {
        assertEquals(LocalDate.of(2027, 2, 1) to LocalDate.of(2027, 2, 28), VsLastMonth.lastMonthRange(LocalDate.of(2027, 3, 31)))
    }

    @Test fun januaryComparesWithDecember() {
        assertEquals(LocalDate.of(2026, 12, 1) to LocalDate.of(2026, 12, 5), VsLastMonth.lastMonthRange(LocalDate.of(2027, 1, 5)))
    }

    @Test fun aMonthFromPaydayComparesTheSameNumberOfDays() {
        // Spec 18.1: with the 25th, 3 Jan is day 10 of "January"; last month's first 10 days are 25 Nov to 4 Dec.
        assertEquals(LocalDate.of(2026, 11, 25) to LocalDate.of(2026, 12, 4), VsLastMonth.lastMonthRange(LocalDate.of(2027, 1, 3), 25))
    }

    @Test fun lessAndMore() {
        assertEquals(VsLastMonth.Line("₹1,800 less than this time last month", VsLastMonth.Way.LESS), VsLastMonth.line(10_000_00, 11_800_00))
        assertEquals(VsLastMonth.Line("₹2,400 more than this time last month", VsLastMonth.Way.MORE), VsLastMonth.line(12_400_00, 10_000_00))
    }

    @Test fun smallDifferencesAreAboutTheSame() {
        assertEquals(VsLastMonth.Way.SAME, VsLastMonth.line(1_050_00, 1_000_00).way)
        // ₹250 on ₹10,000 is 2.5%.
        assertEquals(VsLastMonth.Way.SAME, VsLastMonth.line(10_250_00, 10_000_00).way)
        assertEquals(VsLastMonth.Way.MORE, VsLastMonth.line(10_400_00, 10_000_00).way)
    }

    @Test fun theSwitchIsSavedWithHome() {
        val off = HomeLayout.DEFAULT.withOptions { it.copy(totalsShowCompare = false) }
        assertEquals(false, HomeLayout.decode(off.encode()).options.totalsShowCompare)
        assertEquals(true, HomeLayout.decode(HomeLayout.DEFAULT.encode()).options.totalsShowCompare)
    }
}
