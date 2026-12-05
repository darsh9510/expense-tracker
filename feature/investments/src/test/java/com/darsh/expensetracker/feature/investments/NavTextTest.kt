package com.darsh.expensetracker.feature.investments

import com.darsh.expensetracker.feature.investments.domain.NavStatus
import com.darsh.expensetracker.feature.investments.domain.NavText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** Spec 6.7: what the app says about how fresh the NAVs are. */
class NavTextTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 5, 21, 14, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun updatedToday() {
        assertEquals("Updated today 9:14 PM, NAV of 5 Dec", NavText.status(NavStatus(now, now), LocalDate.of(2026, 12, 5), now, zone))
    }

    @Test fun offlineKeepsTheOldNav() {
        assertEquals("Couldn't update, showing NAV of 3 Dec", NavText.status(NavStatus(now, null, failed = true), LocalDate.of(2026, 12, 3), now, zone))
    }
}
