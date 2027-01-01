package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.MonthSummary
import com.darsh.expensetracker.feature.transactions.domain.ThirdTotal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.YearMonth

/** Spec 10.4 item 1: the third total on the Entries tab. */
class ThirdTotalTest {
    private val now = YearMonth.of(2026, 12)
    private val summary = MonthSummary(spentPaise = 30_000_00, incomePaise = 50_000_00, topCategories = emptyList())

    @Test fun `this month shows safe to spend, the same figure as Home`() {
        assertEquals(ThirdTotal("Available", 12_345_00), EntryList.thirdTotal(now, now, summary, 12_345_00))
    }

    @Test fun `this month below zero shows over by`() {
        assertEquals(ThirdTotal("Over by", 500_00), EntryList.thirdTotal(now, now, summary, -500_00))
    }

    @Test fun `this month while loading shows nothing`() {
        assertNull(EntryList.thirdTotal(now, now, summary, null))
    }

    @Test fun `a past month shows what was left over`() {
        assertEquals(ThirdTotal("Left over", 20_000_00), EntryList.thirdTotal(YearMonth.of(2026, 11), now, summary, 12_345_00))
        val over = summary.copy(spentPaise = 60_000_00)
        assertEquals(ThirdTotal("Left over", -10_000_00), EntryList.thirdTotal(YearMonth.of(2026, 11), now, over, null))
    }

    /** Spec 21.1. */
    @Test fun `a later month shows nothing, its entries are only planned`() {
        assertNull(EntryList.thirdTotal(now.plusMonths(1), now, summary, 12_345_00))
    }
}
