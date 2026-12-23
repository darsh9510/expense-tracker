package com.darsh.expensetracker.feature.sync

import com.darsh.expensetracker.feature.sync.domain.PartnerCode
import com.darsh.expensetracker.feature.sync.domain.PartnerLink
import com.darsh.expensetracker.feature.sync.domain.PartnerRules
import com.darsh.expensetracker.feature.sync.domain.PartnerShares
import com.darsh.expensetracker.feature.sync.domain.PartnerText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

/** Specs 19.1 and 19.2: codes, the saved link, what is shared, and the words on the screen. */
class PartnerRulesTest {
    private val utc = ZoneOffset.UTC
    private fun at(day: Int, hour: Int = 12, minute: Int = 0) = LocalDateTime.of(2026, 12, day, hour, minute).toInstant(utc).toEpochMilli()

    @Test fun typedCodesAreCleaned() {
        assertEquals("KTRM4P", PartnerCode.clean("  ktr m4p "))
        assertEquals("KTRM4P", PartnerCode.clean("KTR-M4P-XYZ"))
        assertTrue(PartnerCode.looksRight("KTRM4P"))
    }

    @Test fun codesWithLookAlikesOrTheWrongLengthAreRefused() {
        assertFalse(PartnerCode.looksRight("KTRM4"))
        assertFalse(PartnerCode.looksRight("KTRM0P")) // 0 is never used
        assertFalse(PartnerCode.looksRight("KTRMOP")) // nor O
        assertFalse(PartnerCode.looksRight("KTRM1P")) // nor 1
    }

    @Test fun theLinkIsSavedAndReadBack() {
        val link = PartnerLink("uuid-1", "Priya", at(23))
        assertEquals(link, PartnerLink.decode(link.encode()))
        assertEquals("Pri ya", PartnerLink.decode(PartnerLink("u", "Pri|ya", 1).encode())!!.partnerName)
        assertNull(PartnerLink.decode(""))
        assertNull(PartnerLink.decode("u|Priya|soon"))
    }

    @Test fun nothingIsSharedUntilTicked() {
        val none = PartnerShares.decode("")
        assertTrue(none.isEmpty)
        assertFalse(none.notes)
    }

    @Test fun ticksAreSavedAndReadBack() {
        val s = PartnerShares().withAccount("hdfc", true).withAccount("cash", true).withBudget("all", true).withAccount("cash", false).copy(notes = true)
        assertEquals("a=hdfc;b=all;notes=1", s.encode())
        assertEquals(s, PartnerShares.decode(s.encode()))
    }

    @Test fun cloudRefusalsAreInPlainWords() {
        assertEquals("That code didn't work. Ask for a new one.", PartnerText.error("bad code"))
        assertEquals("That's your own code.", PartnerText.error("own code"))
        assertTrue(PartnerText.error("already linked").startsWith("One of you is already linked"))
        assertTrue(PartnerText.error("Could not find the function public.create_partner_code").contains("0005_partner.sql"))
        assertEquals("That didn't work. Try again in a moment.", PartnerText.error(null))
    }

    @Test fun linkedLineAndDefaultName() {
        assertEquals("Linked with Priya since 23 Dec", PartnerText.since(PartnerLink("u", "Priya", at(23)), utc))
        assertEquals("Darsh.p", PartnerText.defaultName("darsh.p@example.com"))
        assertEquals("Your partner", PartnerText.defaultName("@x"))
    }

    @Test fun peopleRowSaysWhatIsShared() {
        assertEquals("Priya shares 2 accounts and 1 budget", PartnerText.shareSummary("Priya", 2, 1))
        assertEquals("Priya shares 1 account", PartnerText.shareSummary("Priya", 1, 0))
        assertNull(PartnerText.shareSummary("Priya", 0, 0))
    }

    @Test fun entriesNeverNamePeople() {
        assertEquals("Money in", PartnerRules.entryTitle("DEBT", true, null, null, null, false))
        assertEquals("Money out", PartnerRules.entryTitle("DEBT", false, "Food", null, null, false))
    }

    @Test fun transfersNameTheOtherAccountOnlyWhenItIsShared() {
        assertEquals("Transfer to Cash", PartnerRules.entryTitle("TRANSFER", false, null, null, "Cash", true))
        assertEquals("Transfer out", PartnerRules.entryTitle("TRANSFER", false, null, null, "Secret", false))
        assertEquals("Transfer in", PartnerRules.entryTitle("TRANSFER", true, null, null, null, false))
    }

    @Test fun spendingIsNamedByCategory() {
        assertEquals("Food › Groceries", PartnerRules.entryTitle("EXPENSE", false, "Food", "Groceries", null, false))
        assertEquals("Income", PartnerRules.entryTitle("INCOME", true, null, null, null, false))
        assertEquals("Balance fix", PartnerRules.entryTitle("ADJUSTMENT", true, null, null, null, false))
    }

    @Test fun updatedLine() {
        val now = at(23, 12)
        assertEquals("Updated just now", PartnerRules.updatedText(now - 20_000, now, utc))
        assertEquals("Updated 1 minute ago", PartnerRules.updatedText(at(23, 11, 59), now, utc))
        assertEquals("Updated 3 hours ago", PartnerRules.updatedText(at(23, 9), now, utc))
        assertEquals("Updated on 21 Dec", PartnerRules.updatedText(at(21), now, utc))
    }

    @Test fun accountEntriesGoMonthByMonth() {
        val e = listOf(
            com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot.Entry("1", "a", "2026-11-03", "Food", null, -100),
            com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot.Entry("2", "a", "2026-12-20", "Food", null, -200),
            com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot.Entry("3", "a", "2026-12-21", "Food", null, -300),
            com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot.Entry("4", "b", "2026-10-01", "Food", null, -400),
        )
        assertEquals(listOf(java.time.YearMonth.of(2026, 12), java.time.YearMonth.of(2026, 11)), PartnerRules.months(e, "a"))
        assertEquals(listOf("3", "2"), PartnerRules.entriesIn(e, "a", java.time.YearMonth.of(2026, 12)).map { it.id })
    }

    @Test fun offlineLineSaysWhenTheCopyIsFrom() {
        assertEquals("Offline. Showing what Priya shared at 10:42 AM.", PartnerRules.offlineText("Priya", at(23, 10, 42), at(23, 15), utc))
        assertEquals("Offline. Showing what Priya shared on 21 Dec.", PartnerRules.offlineText("Priya", at(21), at(23), utc))
    }
}
