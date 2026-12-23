package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PayMonthTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun startDayOneIsTheCalendarMonth() {
        assertEquals(YearMonth.of(2026, 12), PayMonth.of(d("2026-12-31"), 1))
        assertEquals(d("2026-02-01") to d("2026-02-28"), PayMonth.start(YearMonth.of(2026, 2), 1) to PayMonth.end(YearMonth.of(2026, 2), 1))
        assertNull(PayMonth.dates(YearMonth.of(2026, 2), 1))
    }

    @Test fun the25thNamesTheMonthItEndsIn() {
        assertEquals(YearMonth.of(2026, 12), PayMonth.of(d("2026-12-24"), 25))
        assertEquals(YearMonth.of(2027, 1), PayMonth.of(d("2026-12-25"), 25))
        assertEquals("2026-11-25" to "2026-12-24", PayMonth.range(YearMonth.of(2026, 12), 25))
        assertEquals("25 Nov – 24 Dec", PayMonth.dates(YearMonth.of(2026, 12), 25))
    }

    @Test fun the5thNamesTheMonthItStartsIn() {
        assertEquals(YearMonth.of(2026, 12), PayMonth.of(d("2026-12-05"), 5))
        assertEquals(YearMonth.of(2026, 12), PayMonth.of(d("2027-01-04"), 5))
        assertEquals(YearMonth.of(2026, 11), PayMonth.of(d("2026-12-04"), 5))
        assertEquals("2026-12-05" to "2027-01-04", PayMonth.range(YearMonth.of(2026, 12), 5))
    }

    @Test fun everyDayBelongsToTheMonthWhoseRangeHoldsIt() {
        for (start in 1..28) {
            var date = d("2026-01-01")
            while (date.year < 2028) {
                val m = PayMonth.of(date, start)
                val (from, to) = PayMonth.range(m, start)
                assert(date.toString() in from..to) { "start $start: $date not in $m ($from to $to)" }
                date = date.plusDays(1)
            }
        }
    }

    @Test fun lengthDayNumberAndDaysLeft() {
        // 25 Jan to 24 Feb 2026 is "February": 31 days.
        assertEquals(31, PayMonth.length(YearMonth.of(2026, 2), 25))
        assertEquals(1, PayMonth.dayNumber(d("2026-01-25"), 25))
        assertEquals(31, PayMonth.daysLeft(d("2026-01-25"), 25))
        assertEquals(1, PayMonth.daysLeft(d("2026-02-24"), 25))
    }

    @Test fun daysOutsideOneTo28AreHeldIn() {
        assertEquals(28, PayMonth.valid(31))
        assertEquals(1, PayMonth.valid(0))
        assertEquals("25th", PayMonth.dayLabel(25))
        assertEquals("1st (calendar month)", PayMonth.dayLabel(1))
        assertEquals("22nd", PayMonth.dayLabel(22))
        assertEquals("12th", PayMonth.dayLabel(12))
    }
}
