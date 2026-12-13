package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Spec 14.3: which Coming up rows get Paid, and the date a payment is saved with. */
class UpcomingPayTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun row(kind: UpcomingKind, id: String, date: String, pay: String?) =
        Upcoming(kind, id, id, d(date), 100_00, MoneyFlow.OUT, null, "Repeat", null, pay)

    @Test fun onlyTheSoonestDateOfEachBillGetsPaid() {
        val list = listOf(
            row(UpcomingKind.SUBSCRIPTION, "gym", "2026-12-14", "sub_pay:gym"),
            row(UpcomingKind.SUBSCRIPTION, "gym", "2026-12-21", "sub_pay:gym"),
            row(UpcomingKind.RECURRING, "rent", "2026-12-15", null),
            row(UpcomingKind.SIP, "gym", "2026-12-20", "sip_pay:gym:2026-12-20"),
        )
        assertEquals(listOf("sub_pay:gym", null, null, "sip_pay:gym:2026-12-20"), UpcomingPay.firstOnly(list).map { it.payRoute })
    }

    @Test fun payingEarlyIsDatedToday() {
        assertEquals(d("2026-12-12"), UpcomingPay.paidOn(d("2026-12-20"), d("2026-12-12")))
        assertEquals(d("2026-12-12"), UpcomingPay.paidOn(d("2026-12-12"), d("2026-12-12")))
        // Overdue: the date it was due.
        assertEquals(d("2026-12-10"), UpcomingPay.paidOn(d("2026-12-10"), d("2026-12-12")))
    }
}
