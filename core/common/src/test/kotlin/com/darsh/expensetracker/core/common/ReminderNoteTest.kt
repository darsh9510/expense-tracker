package com.darsh.expensetracker.core.common

import com.darsh.expensetracker.core.common.DailyReminders.Slot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 12.3: a livelier daily reminder. */
class ReminderNoteTest {
    private val day = LocalDate.of(2026, 12, 12)
    private val all = DailyReminders.DEFAULTS.mapIndexed { i, t -> Slot(i + 1, t, true) }
    private fun note(slot: Int, spent: Long, received: Long, lastH: Int?, lastDay: LocalDate = day, hide: Boolean = false) =
        DailyReminders.note(all[slot - 1], all, spent, received, lastH?.let { lastDay.atTime(it, 15) }, day.atTime(18, 30), hide, h24 = false)

    @Test fun titleShowsTodaysSpentAndReceived() {
        val n = note(2, 640_00, 0, 16)
        assertEquals("Today: spent ₹640 · received ₹0", n.title)
        assertTrue(n.text.startsWith("Last entry at 4:15 PM. "))
        assertTrue(DailyReminders.QUESTIONS.any { n.text.endsWith(it) })
    }

    @Test fun nothingAddedTodayUsesYesterdaysTime() {
        val n = note(2, 0, 0, 21, lastDay = day.minusDays(1))
        assertEquals("Nothing logged today yet", n.title)
        assertEquals("Last entry yesterday at 9:15 PM. Spent anything today?", n.text)
    }

    @Test fun anOlderLastEntryNamesItsDay() {
        val n = note(1, 0, 0, 20, lastDay = LocalDate.of(2026, 12, 9))
        assertEquals("Last entry on 9 Dec at 8:15 PM. Spent anything today?", n.text)
    }

    @Test fun lastReminderWithNothingSpentAsksAboutANoSpendDay() {
        val n = note(3, 0, 5_000_00, 12)
        assertEquals("No spending logged today", n.title)
        assertEquals("A no-spend day, or something to add?", n.text)
    }

    @Test fun lastReminderIsTheLastOneThatIsOn() {
        val twoOn = listOf(all[0], all[1], all[2].copy(enabled = false))
        val n = DailyReminders.note(twoOn[1], twoOn, 0, 0, day.atTime(9, 0), day.atTime(18, 30), h24 = false)
        assertEquals("No spending logged today", n.title)
    }

    @Test fun neverAddedAnything() {
        val n = note(1, 0, 0, null)
        assertEquals("Log your spending", n.title)
        assertEquals("Add your first expense to start.", n.text)
    }

    @Test fun twoRemindersOnTheSameDayNeverAskTheSameQuestion() {
        repeat(366) { d ->
            val date = LocalDate.of(2026, 1, 1).plusDays(d.toLong())
            val qs = all.map { DailyReminders.question(it, date) }
            assertEquals(3, qs.toSet().size)
        }
    }

    @Test fun hideAmountsHidesThem() {
        val n = note(2, 640_00, 1_000_00, 16, hide = true)
        assertEquals("Today: spent ₹ ••••• · received ₹ •••••", n.title)
        assertFalse(n.title.contains("640"))
    }

    @Test fun theLockScreenShowsNoAmounts() {
        val n = note(2, 640_00, 0, 16)
        assertEquals("Anything new to log?", n.locked)
        assertNotEquals(n.title, n.locked)
    }

    @Test fun largeAmountsUseIndianGrouping() {
        assertEquals("Today: spent ₹1,25,000 · received ₹0", note(2, 1_25_000_00, 0, 16).title)
    }

    @Test fun timesFollowThe24HourStyle() {
        val n = DailyReminders.note(all[1], all, 100_00, 0, day.atTime(16, 15), day.atTime(18, 30), h24 = true)
        assertTrue(n.text.startsWith("Last entry at 16:15. "))
    }
}
