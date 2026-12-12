package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/** Spec 12.9 checks: swiping between months on Entries. */
class MonthSwipeTest {
    private val now = YearMonth.of(2026, 12)
    private val dec = now
    private val nov = YearMonth.of(2026, 11)

    @Test fun swipingRightShowsTheMonthBefore() {
        assertEquals(nov, MonthSwipe.target(dec, dragPx = 300f, thresholdPx = 200f, now = now))
    }

    @Test fun swipingLeftShowsTheMonthAfter() {
        assertEquals(dec, MonthSwipe.target(nov, dragPx = -300f, thresholdPx = 200f, now = now))
    }

    @Test fun noFutureMonths() {
        assertNull(MonthSwipe.target(dec, dragPx = -300f, thresholdPx = 200f, now = now))
        assertFalse(MonthSwipe.canGo(dec, back = false, now = now))
    }

    @Test fun theOldestMonthBouncesBack() {
        val oldest = YearMonth.of(2026 - MonthChoice.YEARS_BACK, 1)
        assertEquals(oldest, MonthSwipe.oldest(now))
        assertNull(MonthSwipe.target(oldest, dragPx = 300f, thresholdPx = 200f, now = now))
        assertFalse(MonthSwipe.canGo(oldest, back = true, now = now))
        assertTrue(MonthSwipe.canGo(nov, back = true, now = now))
    }

    @Test fun aShortDragBouncesBack() {
        assertNull(MonthSwipe.target(nov, dragPx = 120f, thresholdPx = 200f, now = now))
    }

    @Test fun aMostlyUpAndDownDragIsNotASwipe() {
        assertFalse(MonthSwipe.isSideways(dx = 30f, dy = 40f, slop = 18f))
        assertFalse(MonthSwipe.isSideways(dx = 30f, dy = 16f, slop = 18f))
        assertFalse(MonthSwipe.isSideways(dx = 10f, dy = 0f, slop = 18f))
        assertTrue(MonthSwipe.isSideways(dx = -40f, dy = 10f, slop = 18f))
    }
}
