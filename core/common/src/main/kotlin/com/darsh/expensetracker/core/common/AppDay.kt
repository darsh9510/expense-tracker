package com.darsh.expensetracker.core.common

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Today, for everything that must move on at midnight (spec 21.1): a planned entry counts in balances from its own
 * date, so a screen left open overnight has to notice the new day.
 */
object AppDay {
    /** Checked at least this often, in case the phone's clock or time zone changes. */
    private const val LONGEST_WAIT_MS = 15 * 60_000L

    /** Today now, then each new day as it starts. Waits on the real clock, never on a test's. */
    fun days(today: () -> LocalDate = { LocalDate.now() }): Flow<LocalDate> = flow {
        while (true) {
            emit(today())
            delay(waitMs(LocalDateTime.now()))
        }
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    /** How long to wait before looking at the date again: until just after midnight, or [LONGEST_WAIT_MS]. */
    fun waitMs(now: LocalDateTime): Long =
        (ChronoUnit.MILLIS.between(now, now.toLocalDate().plusDays(1).atStartOfDay()) + 500).coerceIn(500, LONGEST_WAIT_MS)
}
