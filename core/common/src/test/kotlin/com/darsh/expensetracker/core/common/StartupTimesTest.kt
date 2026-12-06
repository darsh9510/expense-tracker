package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupTimesTest {
    @Test fun eachStepIsKeptOnceInOrder() {
        StartupTimes.clear()
        StartupTimes.mark("Database open")
        StartupTimes.mark("Home: this month")
        StartupTimes.mark("Database open")
        val lines = StartupTimes.lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].endsWith("Database open"))
        assertTrue(lines[1].endsWith("Home: this month"))
        assertTrue(lines[0].matches(Regex("\\d+\\.\\d\\d s  .+")))
    }
}
