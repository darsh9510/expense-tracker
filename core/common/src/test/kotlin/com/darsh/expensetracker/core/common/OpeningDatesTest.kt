package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Spec 10.1: entries dated before an account's opening date. */
class OpeningDatesTest {

    private val cash = OpeningDates.Account("acc_cash", "Cash", LocalDate.of(2026, 12, 5), 0)
    private val bank = OpeningDates.Account("acc_bank", "Bank", LocalDate.of(2026, 1, 1), 1_000_00)

    @Test fun `an entry the day before the opening date clashes`() {
        val c = OpeningDates.clash(LocalDate.of(2026, 12, 4), listOf(cash))!!
        assertEquals(listOf(cash), c.accounts)
        assertEquals("Before Cash's opening date (5 Dec 2026), so it won't count in Cash's balance or safe to spend.", c.text)
        assertEquals("Use 5 Dec", c.useLabel)
        assertEquals("Count it from 4 Dec", c.countFromLabel)
        assertEquals("Cash's opening balance of ₹0 will apply from 4 Dec.", c.countFromNote)
    }

    @Test fun `an entry on the opening date counts`() {
        assertNull(OpeningDates.clash(LocalDate.of(2026, 12, 5), listOf(cash)))
    }

    @Test fun `a transfer names only the account that clashes`() {
        val c = OpeningDates.clash(LocalDate.of(2026, 12, 4), listOf(bank, cash))!!
        assertEquals(listOf(cash), c.accounts)
    }

    @Test fun `both accounts clashing are named in one line`() {
        val c = OpeningDates.clash(LocalDate.of(2025, 6, 1), listOf(bank, cash))!!
        assertEquals(
            "Before the opening dates of Bank (1 Jan 2026) and Cash (5 Dec 2026), so it won't count in their balances or safe to spend.",
            c.text,
        )
        assertEquals("Use 5 Dec", c.useLabel)
    }

    @Test fun `missing accounts and the same account twice are handled`() {
        assertNull(OpeningDates.clash(LocalDate.of(2026, 12, 4), listOf(null)))
        assertEquals(1, OpeningDates.clash(LocalDate.of(2026, 12, 4), listOf(cash, cash))!!.accounts.size)
    }

    @Test fun `counts read naturally`() {
        assertNull(OpeningDates.beforeText(0))
        assertEquals("1 entry is before this date and won't count.", OpeningDates.beforeText(1))
        assertEquals("4 entries are before this date and won't count.", OpeningDates.beforeText(4))
        assertEquals("3 entries before the opening date", OpeningDates.listTitle(3))
    }
}
