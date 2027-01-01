package com.darsh.expensetracker.feature.planning

import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingKind
import com.darsh.expensetracker.feature.planning.domain.Planner
import com.darsh.expensetracker.feature.planning.domain.SpendAccount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The checks of specs 6.3 and 6.4 that need no phone. */
class PlannerTest {
    private val today = LocalDate.of(2026, 12, 5)
    private fun item(kind: UpcomingKind, paise: Long, date: String, flow: MoneyFlow = MoneyFlow.OUT, account: String? = "hdfc") =
        Upcoming(kind, kind.name, kind.name, LocalDate.parse(date), paise, flow, account, "Repeat", null)

    @Test fun theSpecExampleAddsUp() {
        val accounts = listOf(
            SpendAccount("hdfc", "BANK", 40_000_00, true),
            SpendAccount("cash", "CASH", 1_000_00, true),
            SpendAccount("card", "CREDIT_CARD", -8_000_00, true),
        )
        val upcoming = listOf(
            item(UpcomingKind.SUBSCRIPTION, 649_00, "2026-12-20"),
            item(UpcomingKind.SIP, 5_000_00, "2026-12-25"),
            item(UpcomingKind.CARD, 8_000_00, "2026-12-18"), // already in what the card owes
            item(UpcomingKind.RECURRING, 50_000_00, "2027-01-01", MoneyFlow.IN), // next month, and income
        )
        val s = Planner.safeToSpend(today, accounts, upcoming, goalPlansLeftPaise = 2_000_00)
        assertEquals(25_351_00L, s.totalPaise)
        assertEquals(27, s.daysLeft)
        assertEquals(938_00L, s.perDayPaise)
        assertEquals("₹25,351 safe to spend", Planner.headline(s))
        assertEquals("₹938 a day for 27 days", Planner.perDayText(s))
    }

    @Test fun aSubscriptionOnACardIsCountedOnce() {
        val accounts = listOf(SpendAccount("hdfc", "BANK", 10_000_00, true), SpendAccount("card", "CREDIT_CARD", 0, true))
        val s = Planner.safeToSpend(today, accounts, listOf(item(UpcomingKind.SUBSCRIPTION, 649_00, "2026-12-20", account = "card")), 0)
        assertEquals(10_000_00L - 649_00L, s.totalPaise)
    }

    @Test fun accountNotInNetWorthAndInvestmentsAreLeftOut() {
        val accounts = listOf(SpendAccount("hdfc", "BANK", 10_000_00, true), SpendAccount("dad", "BANK", 90_000_00, false), SpendAccount("groww", "INVESTMENT", 50_000_00, true))
        assertEquals(10_000_00L, Planner.safeToSpend(today, accounts, emptyList(), 0).totalPaise)
    }

    @Test fun belowZeroIsOver() {
        val s = Planner.safeToSpend(today, listOf(SpendAccount("hdfc", "BANK", 1_000_00, true)), listOf(item(UpcomingKind.SIP, 4_200_00, "2026-12-25")), 0)
        assertEquals("₹3,200 over", Planner.headline(s))
        assertNull(Planner.perDayText(s))
    }

    @Test fun lastDayPerDayIsTheWhole() {
        val s = Planner.safeToSpend(LocalDate.of(2026, 12, 31), listOf(SpendAccount("hdfc", "BANK", 1_234_00, true)), emptyList(), 0)
        assertEquals("₹1,234 a day for 1 day", Planner.perDayText(s))
    }

    @Test fun totalOutCountsMoneyGoingOutOnly() {
        val items = listOf(
            item(UpcomingKind.SUBSCRIPTION, 649_00, "2026-12-20"),
            item(UpcomingKind.RECURRING, 50_000_00, "2027-01-01", MoneyFlow.IN),
            item(UpcomingKind.RECURRING, 2_000_00, "2026-12-10", MoneyFlow.MOVE),
            item(UpcomingKind.CARD, 8_000_00, "2026-12-18"),
        )
        assertEquals(8_649_00L, Planner.totalOut(items))
        assertEquals("Today", Planner.dayLabel(today, today))
        assertEquals("Tomorrow", Planner.dayLabel(today.plusDays(1), today))
        assertEquals("Mon 14 Dec", Planner.dayLabel(LocalDate.of(2026, 12, 14), today))
    }

    /** D-70: each account's own safe to spend, and the part no one account carries, add up to the total. */
    @Test fun eachAccountAddsUpToTheTotal() {
        val accounts = listOf(
            SpendAccount("hdfc", "BANK", 40_000_00, true, "HDFC"),
            SpendAccount("cash", "CASH", 1_000_00, true, "Cash"),
            SpendAccount("card", "CREDIT_CARD", -8_000_00, true, "Card"),
            SpendAccount("dad", "BANK", 90_000_00, false, "Dad"),
        )
        val upcoming = listOf(
            item(UpcomingKind.SUBSCRIPTION, 649_00, "2026-12-20"),
            item(UpcomingKind.SIP, 5_000_00, "2026-12-25"),
            item(UpcomingKind.SUBSCRIPTION, 199_00, "2026-12-22", account = "card"),
        )
        val s = Planner.safeToSpend(today, accounts, upcoming, goalPlansLeftPaise = 2_000_00)
        assertEquals(listOf("HDFC", "Cash"), s.accounts.map { it.name })
        assertEquals(40_000_00L - 649_00L - 5_000_00L, s.accounts[0].totalPaise)
        assertEquals(1_000_00L, s.accounts[1].totalPaise)
        // Owed on the card, goals, and the bill paid by card come off the total only.
        assertEquals(-(8_000_00L + 2_000_00L + 199_00L), s.sharedPaise)
        assertEquals(s.totalPaise, s.accounts.sumOf { it.totalPaise } + s.sharedPaise)
    }

    /** Spec 21.1: a planned expense is set aside in its own month; planned income is never counted early. */
    @Test fun aPlannedExpenseIsSetAsideOnlyInItsMonth() {
        val accounts = listOf(SpendAccount("hdfc", "BANK", 10_000_00, true))
        val later = item(UpcomingKind.PLANNED, 5_000_00, "2027-01-02")
        val income = item(UpcomingKind.PLANNED, 7_000_00, "2026-12-20", MoneyFlow.IN)
        assertEquals(10_000_00L, Planner.safeToSpend(today, accounts, listOf(later, income), 0).totalPaise)
        assertEquals(5_000_00L, Planner.safeToSpend(LocalDate.of(2027, 1, 1), accounts, listOf(later), 0).totalPaise)
        assertEquals(6_000_00L, Planner.safeToSpend(today, accounts, listOf(item(UpcomingKind.PLANNED, 4_000_00, "2026-12-28")), 0).totalPaise)
    }
}
