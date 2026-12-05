package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Spec 4.1 checks that don't need a phone. */
class RemindersTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val day = LocalDate.of(2026, 12, 15)
    private val nine = Reminders.fireAt(day, zone)
    private val minute = 60_000L
    private val hour = 60 * minute
    private val notice = Notice(ReminderChannel.CARD_PAYMENTS, "HDFC card", "₹12,400 due on 18 Dec")
    private fun planned(at: Long = nine, key: String = "card1:before") = PlannedReminder("CARD_DUE", key, at, notice)
    private var ids = 0
    private val newId = { "r${++ids}" }

    @Test fun nineAmIsNineInTheMorningLocalTime() {
        assertEquals(java.time.ZonedDateTime.of(2026, 12, 15, 9, 0, 0, 0, zone).toInstant().toEpochMilli(), nine)
    }

    @Test fun nextRunIsTodayAtNineBeforeNineAndTomorrowAfter() {
        assertEquals(hour, Reminders.delayToNextRun(nine - hour, zone))
        assertEquals(24 * hour - 5 * minute, Reminders.delayToNextRun(nine + 5 * minute, zone))
        assertEquals(24 * hour, Reminders.delayToNextRun(nine, zone))
    }

    @Test fun aReminderDueTodayFiresWhenTheJobRunsAtNineOhFive() {
        val run = Reminders.run(emptyList(), listOf(planned()), nine + 5 * minute, newId)
        assertEquals(listOf(planned()), run.toShow)
        assertEquals(nine + 5 * minute, run.upserts.single().lastFiredAt)
    }

    @Test fun theJobRunningTwiceInADayFiresItOnce() {
        val first = Reminders.run(emptyList(), listOf(planned()), nine + 5 * minute, newId)
        val second = Reminders.run(first.upserts, listOf(planned()), nine + 3 * hour, newId)
        assertTrue(second.toShow.isEmpty())
        assertTrue(second.upserts.isEmpty())
    }

    @Test fun phoneOffForThreeDaysFiresEachReminderOnce() {
        val threeDaysLater = nine + 3 * 24 * hour
        val first = Reminders.run(emptyList(), listOf(planned()), threeDaysLater, newId)
        assertEquals(1, first.toShow.size)
        val again = Reminders.run(first.upserts, listOf(planned()), threeDaysLater + hour, newId)
        assertTrue(again.toShow.isEmpty())
    }

    @Test fun notYetDueDoesNotFire() {
        val run = Reminders.run(emptyList(), listOf(planned()), nine - minute, newId)
        assertTrue(run.toShow.isEmpty())
        assertEquals(null, run.upserts.single().lastFiredAt)
    }

    @Test fun theNextOccurrenceFiresAfterTheLastOne() {
        val first = Reminders.run(emptyList(), listOf(planned()), nine, newId)
        val nextMonth = Reminders.fireAt(day.plusMonths(1), zone)
        val later = Reminders.run(first.upserts, listOf(planned(at = nextMonth)), nextMonth + minute, newId)
        assertEquals(1, later.toShow.size)
        assertEquals(first.upserts.single().id, later.upserts.single().id)
    }

    @Test fun aReminderNoLongerWantedIsTurnedOff() {
        val first = Reminders.run(emptyList(), listOf(planned()), nine - hour, newId)
        val after = Reminders.run(first.upserts, emptyList(), nine + hour, newId)
        assertTrue(after.toShow.isEmpty())
        assertFalse(after.upserts.single().enabled)
    }

    @Test fun isDueRules() {
        assertTrue(Reminders.isDue(nine, null, nine))
        assertFalse(Reminders.isDue(nine, nine, nine + hour))
        assertTrue(Reminders.isDue(nine, nine - 24 * hour, nine))
    }
}
