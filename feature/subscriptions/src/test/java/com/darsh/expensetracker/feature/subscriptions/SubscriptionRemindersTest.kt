package com.darsh.expensetracker.feature.subscriptions

import com.darsh.expensetracker.core.common.Reminders
import com.darsh.expensetracker.feature.subscriptions.domain.BillingCycle
import com.darsh.expensetracker.feature.subscriptions.domain.SubscriptionReminders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** Spec 4.5 checks. */
class SubscriptionRemindersTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun d(m: Int, day: Int) = LocalDate.of(2026, m, day)
    private fun plan(due: LocalDate, days: Int?, today: LocalDate, cycle: BillingCycle = BillingCycle.MONTHLY) =
        SubscriptionReminders.plan("s1", "Spotify", 119_00, cycle, due, days, today, zone, "subscription:s1")

    @Test fun twoDaysBeforeTheRenewal() {
        val p = plan(d(12, 8), 2, d(12, 1))!!
        assertEquals(Reminders.fireAt(d(12, 6), zone), p.fireAt)
        assertEquals("Renews on 8 Dec: ₹119", p.notice.text)
        assertEquals("Spotify", p.notice.title)
        assertEquals("subscription:s1", p.notice.openRoute)
    }

    @Test fun aChangedDateMovesTheReminder() =
        assertEquals(Reminders.fireAt(d(12, 13), zone), plan(d(12, 15), 2, d(12, 1))!!.fireAt)

    @Test fun offMeansNoReminder() = assertNull(plan(d(12, 8), null, d(12, 1)))

    @Test fun afterTheRenewalNothingIsPlanned() = assertNull(plan(d(12, 8), 2, d(12, 9)))

    @Test fun weeklyIsCappedAtSixDays() =
        assertEquals(Reminders.fireAt(d(12, 2), zone), plan(d(12, 8), 10, d(12, 1), BillingCycle.WEEKLY)!!.fireAt)
}
