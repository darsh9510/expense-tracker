package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

/** Times follow the phone's 12 or 24-hour setting (spec 9.6b). */
class ClockStyleTest {
    @Test fun twentyFourHour() {
        assertEquals("18:05", ClockStyle.time(LocalTime.of(18, 5), h24 = true))
        assertEquals("00:30", ClockStyle.time(LocalTime.of(0, 30), h24 = true))
    }

    @Test fun twelveHour() {
        assertEquals("6:05 PM", ClockStyle.time(LocalTime.of(18, 5), h24 = false))
        assertEquals("12:30 AM", ClockStyle.time(LocalTime.of(0, 30), h24 = false))
    }

    @Test fun withADate() {
        val at = LocalDateTime.of(2026, 12, 10, 21, 30)
        assertEquals("10 Dec, 21:30", at.format(ClockStyle.formatter("d MMM, ", h24 = true)))
        assertEquals("10 Dec, 9:30 PM", at.format(ClockStyle.formatter("d MMM, ", h24 = false)))
    }
}
