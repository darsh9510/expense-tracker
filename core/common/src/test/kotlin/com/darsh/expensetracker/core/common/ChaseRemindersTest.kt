package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The checks of spec 14.4 that need no phone. */
class ChaseRemindersTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 12)
    private val rahul = ChasePerson("p1", "Rahul", 1_500_00, false)

    @Test fun sevenDaysShowsOnThatDayAtNine() {
        val days = ChaseReminders.set(emptyMap(), "p1", today.plusDays(7))
        val plan = ChaseReminders.plan(days, listOf(rahul), zone).single()
        assertEquals(Reminders.fireAt(LocalDate.of(2026, 12, 19), zone), plan.fireAt)
        assertEquals("Chase Rahul", plan.notice.title)
        assertEquals("Owes you ₹1,500", plan.notice.text)
        assertEquals("person:p1", plan.notice.openRoute)
        assertEquals(listOf("WhatsApp", "Later"), plan.notice.actions.map { it.label })
        assertEquals("remind:p1:", plan.notice.actions[0].route)
        assertTrue(plan.notice.actions[1].inBackground)
        assertEquals("Reminder on Sat, 19 Dec", ChaseReminders.line(LocalDate.of(2026, 12, 19)))
        // Once: the reminder system shows it when due and not since.
        assertTrue(Reminders.isDue(plan.fireAt, null, plan.fireAt))
        assertTrue(!Reminders.isDue(plan.fireAt, plan.fireAt, plan.fireAt + 1))
    }

    @Test fun settlingUpOrArchivingDropsIt() {
        val days = ChaseReminders.set(emptyMap(), "p1", today.plusDays(7))
        assertTrue(ChaseReminders.plan(days, listOf(rahul.copy(balancePaise = 0)), zone).isEmpty())
        assertTrue(ChaseReminders.kept(days, listOf(rahul.copy(isArchived = true))).isEmpty())
        // They owe less by then: the notice says what they owe that day.
        assertEquals("Owes you ₹500", ChaseReminders.plan(days, listOf(rahul.copy(balancePaise = 500_00)), zone).single().notice.text)
    }

    @Test fun laterMovesItThreeDaysOn() {
        val days = ChaseReminders.later(mapOf("p1" to today), "p1", today)
        assertEquals(LocalDate.of(2026, 12, 15), days["p1"])
    }

    @Test fun aNewOneReplacesTheOld() {
        val days = ChaseReminders.set(ChaseReminders.set(emptyMap(), "p1", today.plusDays(3)), "p1", today.plusDays(14))
        assertEquals(mapOf("p1" to LocalDate.of(2026, 12, 26)), days)
        // A new day is a new reminder key, so it shows even after the old one did.
        assertEquals("p1:2026-12-26", ChaseReminders.plan(days, listOf(rahul), zone).single().key)
    }

    @Test fun savedTextRoundTrips() {
        val days = mapOf("p1" to LocalDate.of(2026, 12, 19), "p2" to LocalDate.of(2027, 1, 2))
        assertEquals(days, ChaseReminders.decode(ChaseReminders.encode(days)))
        assertEquals(emptyMap<String, LocalDate>(), ChaseReminders.decode(""))
        assertEquals(mapOf("p1" to LocalDate.of(2026, 12, 19)), ChaseReminders.decode("p1=2026-12-19;bad;p2=not-a-day"))
    }

    @Test fun onlyADayStillToComeShowsOnThePage() {
        val days = mapOf("p1" to today.minusDays(1))
        assertNull(ChaseReminders.shown(days, "p1", today))
        assertEquals(today, ChaseReminders.shown(mapOf("p1" to today), "p1", today))
    }
}
