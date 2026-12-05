package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.NetWorthMath
import com.darsh.expensetracker.feature.reports.domain.NwAccount
import com.darsh.expensetracker.feature.reports.domain.NwHolding
import com.darsh.expensetracker.feature.reports.domain.NwNav
import com.darsh.expensetracker.feature.reports.domain.NwLine
import com.darsh.expensetracker.feature.reports.domain.NwMove
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 5.7 checks. */
class NetWorthTest {
    private fun d(s: String) = LocalDate.parse(s)
    private fun acc(id: String, type: String, opening: Long, from: String = "2026-01-01", included: Boolean = true) = NwAccount(id, type, opening, d(from), included)

    @Test fun thePartsAddUp() {
        val accounts = listOf(acc("bank", "BANK", 50_000_00), acc("cash", "CASH", 2_000_00), acc("card", "CREDIT_CARD", -8_000_00))
        val lines = listOf(NwLine("rahul", 1_500_00, d("2026-12-01")), NwLine("priya", -500_00, d("2026-12-02")))
        val nw = NetWorthMath.at(null, accounts, emptyList(), lines)
        assertEquals(8_000_00L, nw.cardDuesPaise)
        assertEquals(1_500_00L, nw.owedToYouPaise)
        assertEquals(500_00L, nw.youOwePaise)
        assertEquals(45_000_00L, nw.totalPaise)
    }

    @Test fun accountNotCountedIsLeftOut() {
        val nw = NetWorthMath.at(null, listOf(acc("bank", "BANK", 1_000_00), acc("dad", "BANK", 9_000_00, included = false)), emptyList(), emptyList())
        assertEquals(1_000_00L, nw.totalPaise)
    }

    @Test fun cardInCreditIsMoneyYouHave() {
        val nw = NetWorthMath.at(null, listOf(acc("card", "CREDIT_CARD", 300_00)), emptyList(), emptyList())
        assertEquals(0L, nw.cardDuesPaise)
        assertEquals(300_00L, nw.cashAndBankPaise)
    }

    @Test fun balancesFollowTheAccountRules() {
        val accounts = listOf(acc("bank", "BANK", 10_000_00), acc("sip", "INVESTMENT", 0), acc("card", "CREDIT_CARD", 0))
        val moves = listOf(
            NwMove("bank", null, "INCOME", null, 50_000_00, d("2026-11-01")),
            NwMove("card", null, "EXPENSE", null, 3_000_00, d("2026-11-05")),
            NwMove("bank", "sip", "TRANSFER", null, 5_000_00, d("2026-11-10")),
            NwMove("bank", null, "DEBT", "OUT", 1_000_00, d("2026-11-12")),
            NwMove("bank", "card", "TRANSFER", null, 3_000_00, d("2026-12-02")),
        )
        val lines = listOf(NwLine("rahul", 1_000_00, d("2026-11-12")))
        val nov = NetWorthMath.at(d("2026-11-30"), accounts, moves, lines)
        assertEquals(54_000_00L, nov.cashAndBankPaise)
        assertEquals(5_000_00L, nov.investmentsPaise)
        assertEquals(3_000_00L, nov.cardDuesPaise)
        assertEquals(57_000_00L, nov.totalPaise)
        // Paying the card moves money, so net worth doesn't change.
        assertEquals(57_000_00L, NetWorthMath.at(null, accounts, moves, lines).totalPaise)
    }

    @Test fun pastMonthsAreWorkedOutFromEntries() {
        val accounts = listOf(acc("bank", "BANK", 0, from = "2026-10-01"))
        val moves = listOf(NwMove("bank", null, "INCOME", null, 1_000_00, d("2026-10-05")), NwMove("bank", null, "INCOME", null, 2_000_00, d("2026-11-05")))
        val h = NetWorthMath.history(d("2026-12-05"), accounts, moves, emptyList(), months = 4)
        assertEquals(listOf(YearMonth.of(2026, 9), YearMonth.of(2026, 10), YearMonth.of(2026, 11), YearMonth.of(2026, 12)), h.map { it.first })
        assertEquals(listOf(0L, 1_000_00L, 3_000_00L, 3_000_00L), h.map { it.second.totalPaise })
    }

    @Test fun editingAnOldEntryChangesLaterMonthsToo() {
        val accounts = listOf(acc("bank", "BANK", 0))
        val before = NetWorthMath.history(d("2026-12-05"), accounts, listOf(NwMove("bank", null, "EXPENSE", null, 100_00, d("2026-10-05"))), emptyList(), 3)
        val after = NetWorthMath.history(d("2026-12-05"), accounts, listOf(NwMove("bank", null, "EXPENSE", null, 300_00, d("2026-10-05"))), emptyList(), 3)
        assertEquals(listOf(-100_00L, -100_00L, -100_00L), before.map { it.second.totalPaise })
        assertEquals(listOf(-300_00L, -300_00L, -300_00L), after.map { it.second.totalPaise })
    }

    /** Spec 6.7: an investment account holding funds counts at their value today; other investment accounts at their balance. */
    @Test fun investmentAccountWithFundsUsesLiveValue() {
        val accounts = listOf(acc("groww", "INVESTMENT", 0), acc("ppf", "INVESTMENT", 20_000_00))
        val moves = listOf(NwMove("bank", "groww", "TRANSFER", null, 4_000_00, d("2026-11-05")))
        val holdings = listOf(NwHolding("groww", "uti", false, d("2026-11-05"), 1_000_000, 4_000_00)) // 100 units
        val navs = listOf(NwNav("uti", d("2026-11-05"), 400_000), NwNav("uti", d("2026-12-04"), 450_000))
        val now = NetWorthMath.at(null, accounts, moves, emptyList(), holdings, navs)
        assertEquals(4_500_00L + 20_000_00L, now.investmentsPaise)
        // At the end of November the newest NAV then was ₹40.
        val nov = NetWorthMath.at(d("2026-11-30"), accounts, moves, emptyList(), holdings, navs)
        assertEquals(4_000_00L + 20_000_00L, nov.investmentsPaise)
    }

    @Test fun noNavYetFallsBackToTheBalance() {
        val accounts = listOf(acc("groww", "INVESTMENT", 0))
        val moves = listOf(NwMove("bank", "groww", "TRANSFER", null, 4_000_00, d("2026-11-05")))
        val holdings = listOf(NwHolding("groww", "uti", false, d("2026-11-05"), 1_000_000, 4_000_00))
        assertEquals(4_000_00L, NetWorthMath.at(null, accounts, moves, emptyList(), holdings, emptyList()).investmentsPaise)
        // A purchase still waiting for its NAV counts at what was paid.
        val pending = listOf(NwHolding("groww", "uti", false, d("2026-11-05"), 0, 4_000_00))
        assertEquals(4_000_00L, NetWorthMath.at(null, accounts, moves, emptyList(), pending, emptyList()).investmentsPaise)
    }
}
