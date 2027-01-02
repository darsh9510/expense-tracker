package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 21.2: transfers to send back. */
class SendBackTest {
    @Test fun theTagIsFoundHoweverItsTyped() {
        assertTrue(SendBack.isTag("Send back"))
        assertTrue(SendBack.isTag("  send   BACK "))
        assertFalse(SendBack.isTag("Send"))
    }

    @Test fun whatsLeftNeverGoesBelowZero() {
        assertEquals(10_000_00L, SendBack.left(10_000_00, 0))
        assertEquals(6_000_00L, SendBack.left(10_000_00, 4_000_00))
        assertEquals(0L, SendBack.left(10_000_00, 10_000_00))
        assertEquals(0L, SendBack.left(10_000_00, 12_000_00))
    }

    @Test fun theFormSaysWhatsLeftOrHowFarOver() {
        assertEquals("₹6,000 left to send back.", SendBack.formLine(null, 6_000_00))
        assertEquals("₹6,000 left to send back.", SendBack.formLine(6_000_00, 6_000_00))
        assertEquals("That's ₹500 more than the ₹6,000 left to send back.", SendBack.formLine(6_500_00, 6_000_00))
        assertNull(SendBack.formLine(100, null))
        assertEquals("₹6,000 to send back", SendBack.rowText(6_000_00))
    }

    @Test fun plannedTransfersAreCountedApart() {
        assertEquals("1 transfer", SendBack.countText(1, 0))
        assertEquals("3 transfers, 1 planned", SendBack.countText(3, 1))
        assertEquals("2 planned", SendBack.countText(2, 2))
        assertEquals("Planned for 1 Feb 2027", SendBack.dayText("1 Feb 2027", planned = true))
        assertEquals("1 Feb 2027", SendBack.dayText("1 Feb 2027", planned = false))
    }

    @Test fun homeShowsTheCardEvenWithALayoutSavedBeforeItExisted() {
        val old = HomeLayout.decode("cards=safe:1,accounts:1,latest:1,goals:0;latestCount=3")
        assertEquals(listOf(HomeCard.SAFE, HomeCard.ACCOUNTS, HomeCard.SEND_BACK, HomeCard.LATEST), old.visible())
        // Once you hide it, it stays hidden.
        assertFalse(HomeCard.SEND_BACK in HomeLayout.decode(old.withShown(HomeCard.SEND_BACK, false).encode()).visible())
        // With no Accounts card in the saved text it still shows.
        assertTrue(HomeCard.SEND_BACK in HomeLayout.decode("cards=latest:1").visible())
    }
}
