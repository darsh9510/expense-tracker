package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** D-32: amounts get Indian thousands commas while they are typed. */
class GroupTypedTest {
    private fun shown(raw: String) = Money.groupTyped(raw).first

    @Test fun groupsLikeIndianAmounts() {
        assertEquals("", shown(""))
        assertEquals("5", shown("5"))
        assertEquals("999", shown("999"))
        assertEquals("1,000", shown("1000"))
        assertEquals("10,000", shown("10000"))
        assertEquals("1,00,000", shown("100000"))
        assertEquals("1,08,942.5", shown("108942.5"))
        assertEquals("12,34,56,789.05", shown("123456789.05"))
        assertEquals("1,000.", shown("1000."))
        assertEquals(".5", shown(".5"))
    }

    @Test fun shownTextMatchesWhatShowsInLists() {
        assertEquals(Money.formatList(10894250).removePrefix("₹"), shown("108942.50"))
    }

    @Test fun cursorPositionsFollowTheCommas() {
        val (text, at) = Money.groupTyped("100000")
        assertEquals("1,00,000", text)
        assertEquals(0, at[0])
        assertEquals(2, at[1])
        assertEquals(3, at[2])
        assertEquals(5, at[3])
        assertEquals(8, at[6])
    }
}
