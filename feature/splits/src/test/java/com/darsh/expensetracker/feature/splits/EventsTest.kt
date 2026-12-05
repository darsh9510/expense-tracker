package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.Events
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The event rules from specs/v0.3/3.5-events.md that need no database. */
class EventsTest {
    private fun event(name: String, start: String?, end: String?, archived: Boolean = false) =
        EventItem(name.lowercase(), name, start, end, null, archived)

    private val goa = event("Goa trip", "2026-12-10", "2026-12-14")
    private val party = event("Office party", "2026-11-20", "2026-11-20")
    private val flat = event("Flat expenses", null, null)
    private val old = event("Old trip", "2026-01-01", "2026-01-05", archived = true)

    @Test fun activeEventsComeFirstAndArchivedOnesAreHidden() {
        assertEquals(listOf("Goa trip", "Flat expenses", "Office party"), Events.ordered(listOf(party, old, flat, goa), "2026-12-05").map { it.name })
    }

    @Test fun aSplitDuringTheTripSuggestsIt() {
        assertEquals("Goa trip", Events.suggestFor("2026-12-12", listOf(goa, party, flat))?.name)
        assertEquals("Office party", Events.suggestFor("2026-11-20", listOf(goa, party))?.name)
        assertNull(Events.suggestFor("2026-12-20", listOf(goa, party, flat)))
        assertNull(Events.suggestFor("2026-01-02", listOf(old)))
    }

    @Test fun namesAndDatesAreChecked() {
        assertEquals("Give the event a name, such as Goa trip.", Events.nameError(" "))
        assertEquals("The end date is before the start date.", Events.datesError("2026-12-10", "2026-12-01"))
        assertNull(Events.datesError("2026-12-10", null))
    }

    @Test fun balanceTexts() {
        assertEquals("Rahul owes you ₹1,250 for Goa trip", Events.balanceText("Rahul", 1_250_00, "Goa trip"))
        assertEquals("You owe Priya ₹300 for Goa trip", Events.balanceText("Priya", -300_00, "Goa trip"))
        assertEquals("Settled for Goa trip", Events.balanceText("Amit", 0, "Goa trip"))
    }
}
