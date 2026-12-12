package com.darsh.expensetracker.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 12.5 checks: Back goes to where you were. */
class TrailTest {
    private val parentOf: (String) -> String? = { r ->
        when {
            r.startsWith("card:") -> "accounts"
            r.startsWith("entry_edit:") -> "entry_view:" + r.substringAfter(":")
            else -> null
        }
    }

    @Test fun personEntryBackShowsThePerson() {
        val t = Trail().go("person:rahul").go("entry_view:e1")
        assertEquals("person:rahul", t.back(parentOf).top)
    }

    @Test fun budgetEntryEditBackBackShowsTheBudget() {
        val t = Trail().go("budget:food").go("entry_view:e1").go("entry_edit:e1")
        val once = t.back(parentOf)
        assertEquals("entry_view:e1", once.top)
        assertEquals("budget:food", once.back(parentOf).top)
        assertNull(once.back(parentOf).back(parentOf).top)
    }

    @Test fun savingANewEntryReturnsToThePerson() {
        val t = Trail().go("person:rahul").go("entry_new")
        assertEquals("person:rahul", t.back(parentOf).top)
    }

    @Test fun movingToTrashReturnsToWhereTheEntryWasOpened() {
        val t = Trail().go("where_it_went").go("entry_view:e1").go("entry_edit:e1")
        assertEquals(listOf("where_it_went"), t.dropAbout("e1").routes)
    }

    @Test fun dropAboutLeavesOtherPagesAlone() {
        val t = Trail().go("person:e10").go("entry_view:e1")
        assertEquals(listOf("person:e10"), t.dropAbout("e1").routes)
    }

    @Test fun fromANotificationBackGoesToTheNaturalParentThenHome() {
        val t = Trail.of("card:hdfc")
        val once = t.back(parentOf)
        assertEquals("accounts", once.top)
        assertNull(once.back(parentOf).top)
    }

    @Test fun goingToAPageOnTheTrailGoesBackToIt() {
        val t = Trail().go("person:rahul").go("person_edit:rahul").go("person:rahul")
        assertEquals(listOf("person:rahul"), t.routes)
    }

    @Test fun replaceSwapsThePageOnScreen() {
        val t = Trail().go("events").go("event_new").replace("event:x")
        assertEquals(listOf("events", "event:x"), t.routes)
        assertEquals(listOf("events"), t.replace(null).routes)
    }

    @Test fun theTwentyFirstPageDropsTheOldest() {
        var t = Trail()
        (1..21).forEach { t = t.go("page:$it") }
        assertEquals(Trail.MAX, t.routes.size)
        assertEquals("page:2", t.routes.first())
        assertEquals("page:21", t.top)
    }

    @Test fun survivesBeingSavedAsText() {
        val t = Trail().go("search").go("entry_view:e1")
        assertEquals(t, Trail.decode(t.encode()))
        assertEquals(Trail(), Trail.decode(""))
    }
}
