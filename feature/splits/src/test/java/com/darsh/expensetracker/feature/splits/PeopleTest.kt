package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.People
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The People rules from specs/v0.3/3.1-people.md that need no database. */
class PeopleTest {
    private fun person(name: String, balance: Long = 0, entries: Int = 0, archived: Boolean = false) =
        PersonItem(name.lowercase(), name, null, null, archived, balance, entries)

    @Test fun aTenDigitNumberGetsTheIndianCode() {
        assertEquals("+919876543210", People.normalisePhone("98765 43210"))
        assertEquals("+919876543210", People.normalisePhone("098765-43210"))
        assertEquals("+919876543210", People.normalisePhone("+91 98765 43210"))
        assertEquals("+919876543210", People.normalisePhone("91 9876543210"))
    }

    @Test fun otherCountryCodesAreKept() {
        assertEquals("+14155552671", People.normalisePhone("+1 (415) 555-2671"))
        assertEquals("+447911123456", People.normalisePhone("0044 7911 123456"))
    }

    @Test fun emptyOrBrokenNumbersGiveNothing() {
        assertNull(People.normalisePhone(""))
        assertNull(People.normalisePhone("12345"))
        assertEquals("That number doesn't look right. Include the country code if it's not Indian.", People.phoneError("12345"))
        assertNull(People.phoneError(""))
    }

    @Test fun aSecondRahulIsAllowedAfterAWarning() {
        assertEquals("You already have a Rahul. Add another?", People.sameNameWarning(" rahul ", listOf(person("Rahul"))))
        assertNull(People.sameNameWarning("Priya", listOf(person("Rahul"))))
    }

    @Test fun someoneWhoStillOwesCantBeArchived() {
        assertEquals("Rahul still owes you ₹400. Settle up first.", People.archiveError(person("Rahul", 400_00)))
        assertEquals("You still owe Priya ₹300. Settle up first.", People.archiveError(person("Priya", -300_00)))
        assertNull(People.archiveError(person("Amit")))
    }

    @Test fun onlyPeopleWithNoEntriesCanBeDeleted() {
        assertTrue(People.canDelete(person("Amit")))
        assertFalse(People.canDelete(person("Rahul", entries = 2)))
    }

    @Test fun openBalancesComeFirstAndArchivedPeopleAreHidden() {
        val list = listOf(person("Zara"), person("Amit"), person("Rahul", 400_00), person("Priya", -300_00), person("Old", archived = true))
        assertEquals(listOf("Priya", "Rahul", "Amit", "Zara"), People.ordered(list).map { it.name })
    }

    @Test fun totalsSplitWhatYoureOwedFromWhatYouOwe() {
        val list = listOf(person("Rahul", 400_00), person("Amit", 3_050_00), person("Priya", -300_00))
        assertEquals(3_450_00L to 300_00L, People.totals(list))
        assertEquals("Owes you ₹400", People.balanceText(person("Rahul", 400_00)))
        assertEquals("You owe ₹300", People.balanceText(person("Priya", -300_00)))
        assertEquals("Settled", People.balanceText(person("Amit")))
    }

    // Darsh, 10 Dec 2026: tapping "Owed to you" or "You owe" shows only those people; tapping again shows everyone.
    @Test fun owedToYouShowsOnlyThosePeople() {
        val list = listOf(person("Asha", 400), person("Ben", -300), person("Chen"))
        assertEquals(listOf("Asha"), People.filtered(list, People.Filter.OWED_TO_YOU).map { it.name })
        assertEquals(listOf("Ben"), People.filtered(list, People.Filter.YOU_OWE).map { it.name })
        assertEquals(list, People.filtered(list, null))
    }

    @Test fun tappingTheSameTotalAgainShowsEveryone() {
        assertEquals(People.Filter.OWED_TO_YOU, People.Filter.toggle(null, People.Filter.OWED_TO_YOU))
        assertNull(People.Filter.toggle(People.Filter.OWED_TO_YOU, People.Filter.OWED_TO_YOU))
        assertEquals(People.Filter.YOU_OWE, People.Filter.toggle(People.Filter.OWED_TO_YOU, People.Filter.YOU_OWE))
    }
}
