package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 9.8: most used categories first, the chosen one always in sight, and the "More options" line. */
class EntryLayoutTest {
    private val ids = (1..12).map { "c$it" }

    @Test fun mostUsedFirstThenUsualOrder() {
        val sorted = EntryLayout.byUse(ids, mapOf("c5" to 10, "c9" to 5, "c2" to 1)) { it }
        assertEquals(listOf("c5", "c9", "c2", "c1", "c3"), sorted.take(5))
    }

    @Test fun firstEightKeepTheChosenOne() {
        assertEquals(ids.take(8), EntryLayout.firstFew(ids, "c3") { it })
        assertEquals(ids.take(7) + "c11", EntryLayout.firstFew(ids, "c11") { it })
    }

    @Test fun moreOptionsLine() {
        assertNull(EntryLayout.moreSummary(splitPeople = null, tags = 0))
        assertEquals("Split with 2 people, 1 tag", EntryLayout.moreSummary(splitPeople = 2, tags = 1))
        assertEquals("3 tags", EntryLayout.moreSummary(splitPeople = null, tags = 3))
    }

    @Test fun moreOptionsOpensForAnEditThatUsesThem() {
        assertTrue(EntryLayout.startsOpen(openLastTime = false, editing = true, hasSplit = false, tags = 1))
        assertFalse(EntryLayout.startsOpen(openLastTime = false, editing = false, hasSplit = false, tags = 1))
        assertTrue(EntryLayout.startsOpen(openLastTime = true, editing = false, hasSplit = false, tags = 0))
    }
}
