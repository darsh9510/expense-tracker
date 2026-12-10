package com.darsh.expensetracker.core.common

import com.darsh.expensetracker.core.common.DailyReminders.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/** Checks from specs/v0.9/9.3-daily-reminder.md. */
class DailyRemindersTest {
    private val zone = ZoneOffset.ofHoursMinutes(5, 30)
    private val day = LocalDate.of(2026, 12, 10)
    private fun at(h: Int, m: Int = 0) = day.atTime(h, m)
    private fun ms(h: Int, m: Int = 0) = at(h, m).atZone(zone).toInstant().toEpochMilli()
    private val all = DailyReminders.DEFAULTS.mapIndexed { i, t -> Slot(i + 1, t, true) }

    private fun shown(now: LocalDateTime, lastAdded: Long?, loggedUntil: Long = 0, slots: List<Slot> = all, lastDay: Map<Int, LocalDate?> = emptyMap()) =
        DailyReminders.decide(now, slots, lastDay, loggedUntil, lastAdded, zone).show

    @Test fun noEntriesTodayShowsTheAfternoonOne() {
        assertEquals(1, shown(at(13, 30), lastAdded = null)?.number)
        assertEquals(1, shown(at(13, 30), lastAdded = ms(9) - 86_400_000L)?.number)
    }

    @Test fun lunchAfterTheFirstReminderStillLetsTheEveningOneAsk() {
        val done = mapOf<Int, LocalDate?>(1 to day)
        // Logged at 2 PM (answering the 1:30 PM one): the 6:30 PM reminder is shown.
        assertEquals(2, shown(at(18, 30), lastAdded = ms(14), lastDay = done)?.number)
        // Another at 5 PM: it isn't.
        assertNull(shown(at(18, 30), lastAdded = ms(17), lastDay = done))
    }

    @Test fun anEntryTheAppMadeByItselfDoesNotCount() {
        // Recurring entries are left out of "added by hand" by the database query, so only a morning entry is seen.
        assertEquals(2, shown(at(18, 30), lastAdded = ms(9), lastDay = mapOf(1 to day))?.number)
    }

    @Test fun nothingToAddMovesTheStart() {
        val done = mapOf<Int, LocalDate?>(1 to day, 2 to day)
        // "Nothing to add" at 7 PM and nothing added after: 9:30 PM still asks.
        assertEquals(3, shown(at(21, 30), lastAdded = ms(18, 45), loggedUntil = ms(19), lastDay = done)?.number)
        // Something added at 8 PM: it stays quiet.
        assertNull(shown(at(21, 30), lastAdded = ms(20), loggedUntil = ms(19), lastDay = done))
    }

    @Test fun aReminderTurnedOffIsSkippedAndTheNextLooksFurtherBack() {
        val slots = all.map { if (it.number == 2) it.copy(enabled = false) else it }
        val d = DailyReminders.decide(at(21, 30), slots, mapOf(1 to day), 0, null, zone)
        assertEquals(3, d.show?.number)
        assertEquals(ms(14, 30), d.since)
        assertEquals(DailyReminders.next(at(14), slots), at(21, 30))
    }

    @Test fun eachFiresOnceADayAndMissedOnesAreSkipped() {
        // Phone asleep until 10 PM: only the night one shows, and all three count as done.
        val d = DailyReminders.decide(at(22), all, emptyMap(), 0, null, zone)
        assertEquals(3, d.show?.number)
        assertEquals(listOf(1, 2, 3), d.doneToday)
        assertNull(shown(at(22, 30), null, lastDay = mapOf(1 to day, 2 to day, 3 to day)))
    }

    @Test fun nextCheck() {
        assertEquals(at(13, 30), DailyReminders.next(at(9), all))
        assertEquals(at(13, 30).plusDays(1), DailyReminders.next(at(22), all))
        assertNull(DailyReminders.next(at(9), all.map { it.copy(enabled = false) }))
    }

    @Test fun messages() {
        assertEquals("Anything to log today?", DailyReminders.message(all[0], all, h24 = false))
        assertEquals("Anything to log since 1:30 PM?", DailyReminders.message(all[1], all, h24 = false))
        assertEquals("Anything to log since 13:30?", DailyReminders.message(all[1], all, h24 = true))
    }

    @Test fun timesMustBeInOrderAndAnHourApart() {
        assertNull(DailyReminders.problem(all))
        assertNotNull(DailyReminders.problem(all.map { if (it.number == 2) it.copy(time = LocalTime.of(14, 0)) else it }))
        assertNotNull(DailyReminders.problem(all.map { if (it.number == 3) it.copy(time = LocalTime.of(12, 0)) else it }))
    }
}
