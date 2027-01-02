package com.darsh.expensetracker.core.common

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Spec 21.1: balances and labels move to the new day at midnight. */
class AppDayTest {
    @Test fun startsWithToday() {
        val day = LocalDate.of(2027, 1, 1)
        assertEquals(day, runBlocking { AppDay.days { day }.first() })
    }

    @Test fun waitsUntilJustAfterMidnight() {
        assertEquals(60_500L, AppDay.waitMs(LocalDateTime.of(2027, 1, 1, 23, 59)))
    }

    @Test fun neverWaitsLongerThanAQuarterOfAnHour() {
        assertEquals(15 * 60_000L, AppDay.waitMs(LocalDateTime.of(2027, 1, 1, 9, 0)))
    }
}
