package com.darsh.expensetracker.feature.subscriptions

import com.darsh.expensetracker.feature.subscriptions.domain.BillingCycle
import com.darsh.expensetracker.feature.subscriptions.domain.Subscriptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Spec 4.4 and 4.6 checks that don't need a phone. */
class SubscriptionRulesTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test fun monthlyMovesOneMonth() =
        assertEquals(d(2027, 1, 5), Subscriptions.nextAfter(d(2026, 12, 5), BillingCycle.MONTHLY))

    @Test fun the31stGoesToTheLastDayThenBack() {
        val origin = d(2027, 1, 31)
        val feb = Subscriptions.nextAfter(origin, BillingCycle.MONTHLY, origin)
        assertEquals(d(2027, 2, 28), feb)
        assertEquals(d(2027, 3, 31), Subscriptions.nextAfter(feb, BillingCycle.MONTHLY, origin))
        assertEquals(d(2028, 2, 29), Subscriptions.nextAfter(d(2028, 1, 31), BillingCycle.MONTHLY, d(2027, 1, 31)))
    }

    @Test fun anEditedDateStartsANewSchedule() =
        assertEquals(d(2027, 2, 10), Subscriptions.nextAfter(d(2027, 1, 10), BillingCycle.MONTHLY, d(2026, 6, 31 - 1)))

    @Test fun weeklyQuarterlyAndYearly() {
        assertEquals(d(2026, 12, 12), Subscriptions.nextAfter(d(2026, 12, 5), BillingCycle.WEEKLY))
        assertEquals(d(2027, 3, 5), Subscriptions.nextAfter(d(2026, 12, 5), BillingCycle.QUARTERLY))
        assertEquals(d(2027, 12, 5), Subscriptions.nextAfter(d(2026, 12, 5), BillingCycle.YEARLY))
        assertEquals(d(2029, 2, 28), Subscriptions.nextAfter(d(2028, 2, 29), BillingCycle.YEARLY, d(2028, 2, 29)))
    }

    @Test fun dueTodayIsAddedOnce() {
        val dates = Subscriptions.dueDates(d(2026, 12, 5), BillingCycle.MONTHLY, null, today = d(2026, 12, 5))
        assertEquals(listOf(d(2026, 12, 5)), dates)
        assertEquals(d(2027, 1, 5), Subscriptions.nextAfterAll(d(2026, 12, 5), BillingCycle.MONTHLY, null, dates))
    }

    @Test fun notYetDueAddsNothing() =
        assertTrue(Subscriptions.dueDates(d(2026, 12, 5), BillingCycle.MONTHLY, null, today = d(2026, 12, 4)).isEmpty())

    @Test fun missedWeeksAddOneEntryEach() {
        val dates = Subscriptions.dueDates(d(2026, 12, 1), BillingCycle.WEEKLY, null, today = d(2026, 12, 20))
        assertEquals(listOf(d(2026, 12, 1), d(2026, 12, 8), d(2026, 12, 15)), dates)
    }

    @Test fun missedMonthsFromThe31st() {
        val dates = Subscriptions.dueDates(d(2027, 1, 31), BillingCycle.MONTHLY, null, today = d(2027, 4, 1))
        assertEquals(listOf(d(2027, 1, 31), d(2027, 2, 28), d(2027, 3, 31)), dates)
    }

    @Test fun monthlyTotalRoundsOnce() {
        val t = Subscriptions.totals(listOf(649_00L to BillingCycle.MONTHLY, 1_499_00L to BillingCycle.YEARLY, 99_00L to BillingCycle.WEEKLY))
        assertEquals(1_202_92L, t.monthlyPaise)
        assertEquals(14_435_00L, t.yearlyPaise)
    }

    @Test fun priceTexts() {
        assertEquals("₹649 a month", Subscriptions.priceText(649_00, BillingCycle.MONTHLY))
        assertEquals("₹1,499 a year · ₹124.92 a month", Subscriptions.priceText(1_499_00, BillingCycle.YEARLY))
    }

    @Test fun formNeedsNamePriceAndAccount() {
        val ok = Subscriptions.Form(name = " Netflix ", amountText = "649", nextDue = "2026-12-05", accountId = "card")
        assertEquals(Subscriptions.Check.Valid("Netflix", 649_00, null), Subscriptions.validate(ok))
        assertTrue(Subscriptions.validate(ok.copy(name = "")) is Subscriptions.Check.Invalid)
        assertTrue(Subscriptions.validate(ok.copy(amountText = "0")) is Subscriptions.Check.Invalid)
        assertTrue(Subscriptions.validate(ok.copy(accountId = null)) is Subscriptions.Check.Invalid)
    }
}
