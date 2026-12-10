package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryLayout
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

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

    // Round 2 (D-35): one row per part, four quick categories, a short "When" line.
    @Test fun fourQuickCategoriesKeepTheChosenOne() {
        assertEquals(ids.take(4), EntryLayout.firstFew(ids, "c2", EntryLayout.QUICK) { it })
        assertEquals(ids.take(3) + "c9", EntryLayout.firstFew(ids, "c9", EntryLayout.QUICK) { it })
        assertEquals(ids.take(4), EntryLayout.firstFew(ids, null, EntryLayout.QUICK) { it })
    }

    @Test fun whenLine() {
        val today = LocalDate.of(2026, 12, 10)
        assertEquals("Today", EntryLayout.whenText(today, today, null))
        assertEquals("Today, 14:30", EntryLayout.whenText(today, today, "14:30"))
        assertEquals("Yesterday, 9:05 pm", EntryLayout.whenText(today.minusDays(1), today, "9:05 pm"))
        assertEquals("Tomorrow", EntryLayout.whenText(today.plusDays(1), today, null))
        assertEquals("Fri 4 Dec", EntryLayout.whenText(LocalDate.of(2026, 12, 4), today, null))
        assertEquals("3 Mar 2025", EntryLayout.whenText(LocalDate.of(2025, 3, 3), today, null))
    }

    @Test fun saveButtonSaysWhat() {
        assertEquals("Save expense", EntryLayout.saveLabel(EntryType.EXPENSE))
        assertEquals("Save income", EntryLayout.saveLabel(EntryType.INCOME))
        assertEquals("Save transfer", EntryLayout.saveLabel(EntryType.TRANSFER))
        assertEquals("Save refund", EntryLayout.saveLabel(EntryType.REFUND))
    }

    @Test fun categorySearchIgnoresCaseAndSpaces() {
        assertTrue(EntryLayout.matches("Food", ""))
        assertTrue(EntryLayout.matches("Food", " fo "))
        assertTrue(EntryLayout.matches("Eating out", "OUT"))
        assertFalse(EntryLayout.matches("Food", "bus"))
    }
}
