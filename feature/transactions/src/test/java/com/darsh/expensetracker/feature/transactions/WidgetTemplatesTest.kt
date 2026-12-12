package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.RepeatGuard
import com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 12.4: the rules for template buttons on the widget. */
class WidgetTemplatesTest {
    @Test fun aFifthButtonCantBeSwitchedOn() {
        val four = listOf("a", "b", "c", "d")
        assertEquals(four, WidgetTemplates.toggle(four, "e", on = true))
        assertEquals(listOf("a", "c", "d"), WidgetTemplates.toggle(four, "b", on = false))
        assertEquals(listOf("a", "b", "c"), WidgetTemplates.toggle(listOf("a", "b"), "c", on = true))
    }

    @Test fun theSettingRoundTripsAndDropsRepeats() {
        assertEquals(listOf("a", "b"), WidgetTemplates.decode(WidgetTemplates.encode(listOf("a", "b"))))
        assertEquals(listOf("a", "b"), WidgetTemplates.decode("a, b,,a"))
        assertEquals(emptyList<String>(), WidgetTemplates.decode(""))
    }

    @Test fun buttonsMove() {
        assertEquals(listOf("c", "a", "b"), WidgetTemplates.move(listOf("a", "b", "c"), "c", 0))
        assertEquals(listOf("b", "c", "a"), WidgetTemplates.move(listOf("a", "b", "c"), "a", 9))
    }

    @Test fun aDeletedTemplateDropsOffTheWidget() {
        data class T(val id: String)
        assertEquals(listOf(T("c"), T("a")), WidgetTemplates.pick(listOf("c", "gone", "a"), listOf(T("a"), T("c")), T::id))
    }

    @Test fun eachSizeShowsItsNumberOfButtons() {
        assertEquals(4, WidgetTemplates.shownOn("LARGE"))
        assertEquals(2, WidgetTemplates.shownOn("MEDIUM"))
        assertEquals(0, WidgetTemplates.shownOn("SMALL"))
    }

    @Test fun buttonWords() {
        assertEquals("Chai ₹20", WidgetTemplates.label("Chai", 20_00, hide = false))
        assertEquals("Chai ₹20", WidgetTemplates.label("Chai ₹20", 20_00, hide = false))
        assertEquals("Metro ₹…", WidgetTemplates.label("Metro", null, hide = false))
        assertEquals("Chai", WidgetTemplates.label("Chai ₹20", 20_00, hide = true))
        assertEquals("Rent ₹15,000", WidgetTemplates.label("Rent", 15_000_00, hide = false))
    }

    @Test fun theAddedLine() {
        assertEquals("Added Chai ₹20 at 4:15 PM", WidgetTemplates.addedText("Chai ₹20", 20_00, "4:15 PM", hide = false))
        assertEquals("Added Chai", WidgetTemplates.addedText("Chai ₹20", 20_00, "4:15 PM", hide = true))
    }

    @Test fun aSecondTapWithinThreeSecondsIsIgnored() {
        val guard = RepeatGuard()
        assertTrue(guard.allow("chai", 10_000))
        assertFalse(guard.allow("chai", 12_999))
        assertTrue(guard.allow("metro", 12_999))
        assertTrue(guard.allow("chai", 13_000))
    }
}
