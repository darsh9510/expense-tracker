package com.darsh.expensetracker.core.common

import com.darsh.expensetracker.core.common.CardMove.Kind.CHARGE
import com.darsh.expensetracker.core.common.CardMove.Kind.PAYMENT
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Spec 4.3 checks. Statement on the 28th, due on the 18th. */
class CardRemindersTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun d(m: Int, day: Int) = LocalDate.of(2026, m, day)
    private fun status(moves: List<CardMove>, today: LocalDate) = CardCycle.status(moves, 28, 18, null, today, d(1, 1))
    private val bill = listOf(CardMove(d(11, 20), 12_400_00, CHARGE))
    private var ids = 0

    /** Runs the reminder rules day by day, as the 9 AM job would, and returns what showed on each day. */
    private fun simulate(moves: (LocalDate) -> List<CardMove>, from: LocalDate, to: LocalDate, days: Int? = 3): Map<LocalDate, List<Notice>> {
        var saved = emptyList<ReminderRow>()
        val shown = mutableMapOf<LocalDate, List<Notice>>()
        var day = from
        while (day <= to) {
            val now = Reminders.fireAt(day, zone) + 5 * 60_000
            val planned = CardReminders.plan("card1", "HDFC card", status(moves(day), day), days, day, zone)
            val run = Reminders.run(saved, planned, now) { "r${++ids}" }
            val byId = run.upserts.associateBy { it.id }
            saved = saved.map { byId[it.id] ?: it } + run.upserts.filter { u -> saved.none { it.id == u.id } }
            if (run.toShow.isNotEmpty()) shown[day] = run.toShow.map { it.notice }
            day = day.plusDays(1)
        }
        return shown
    }

    @Test fun firesThreeDaysBeforeWithTheBilledAmount() {
        val shown = simulate({ bill }, d(11, 29), d(12, 16))
        assertEquals(setOf(d(12, 15)), shown.keys)
        assertEquals("₹12,400 due on 18 Dec", shown.getValue(d(12, 15)).single().text)
        assertEquals("card:card1", shown.getValue(d(12, 15)).single().openRoute)
    }

    @Test fun stillUnpaidOnTheDueDateFiresAgain() {
        val shown = simulate({ bill }, d(11, 29), d(12, 20))
        assertEquals(setOf(d(12, 15), d(12, 18)), shown.keys)
        assertEquals("₹12,400 due today", shown.getValue(d(12, 18)).single().text)
    }

    @Test fun paidBeforeTheDueDateMeansNoDueDayReminder() {
        val paidOn16 = { day: LocalDate -> if (day >= d(12, 16)) bill + CardMove(d(12, 16), 12_400_00, PAYMENT) else bill }
        val shown = simulate(paidOn16, d(11, 29), d(12, 20))
        assertEquals(setOf(d(12, 15)), shown.keys)
    }

    @Test fun partPaymentShowsWhatIsLeft() {
        val part = { day: LocalDate -> if (day >= d(12, 16)) bill + CardMove(d(12, 16), 10_000_00, PAYMENT) else bill }
        assertEquals("₹2,400 due today", simulate(part, d(11, 29), d(12, 18)).getValue(d(12, 18)).single().text)
    }

    @Test fun nothingBilledMeansNoReminder() {
        assertTrue(simulate({ emptyList() }, d(11, 29), d(12, 20)).isEmpty())
    }

    @Test fun reminderOffMeansNoReminder() {
        assertTrue(simulate({ bill }, d(11, 29), d(12, 20), days = null).isEmpty())
    }

    @Test fun aReminderBeforeTheStatementFiresOnTheStatementDate() {
        // Statement on the 10th, due on the 15th, ten days before would be the 5th.
        val s = CardCycle.status(listOf(CardMove(d(12, 1), 500_00, CHARGE)), 10, 15, null, d(12, 11), d(1, 1))
        val before = CardReminders.plan("c", "Card", s, 10, d(12, 11), zone).first { it.key == "c:before" }
        assertEquals(Reminders.fireAt(d(12, 10), zone), before.fireAt)
    }

    @Test fun phoneOffUntilAfterTheDueDateFiresNothingStale() {
        assertTrue(simulate({ bill }, d(12, 19), d(12, 25)).isEmpty())
    }
}
