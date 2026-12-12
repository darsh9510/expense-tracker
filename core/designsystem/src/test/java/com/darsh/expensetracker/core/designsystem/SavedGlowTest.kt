package com.darsh.expensetracker.core.designsystem

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/** Spec 12.10 checks: what glows after a save, and the "Saved in October 2026 · Show" line. */
class SavedGlowTest {
    @After fun tidy() = SavedGlow.clear()

    @Test fun aSavedEntryGlowsForAMoment() {
        SavedGlow.mark("e1", "2026-12-12", now = 1_000)
        assertTrue(SavedGlow.isGlowing("e1", now = 2_000))
        assertFalse(SavedGlow.isGlowing("e1", now = 1_000 + SavedGlow.SHORT_MS + 1))
        assertFalse(SavedGlow.isGlowing("e2", now = 2_000))
    }

    @Test fun threeSavedInARowAllGlow() {
        listOf("a", "b", "c").forEach { SavedGlow.mark(it, "2026-12-12", now = 1_000) }
        assertTrue(listOf("a", "b", "c").all { SavedGlow.isGlowing(it, now = 1_500) })
    }

    @Test fun onceShownItRunsOutSoon() {
        SavedGlow.mark("q", "2026-12-12", ttlMs = SavedGlow.LONG_MS, now = 0)
        assertTrue(SavedGlow.isGlowing("q", now = 60_000))
        SavedGlow.glowed("q", now = 60_000)
        assertFalse(SavedGlow.isGlowing("q", now = 63_000))
    }

    @Test fun savedIntoAnotherMonth() {
        SavedGlow.mark("e1", "2026-10-03", now = 1_000)
        assertEquals(YearMonth.of(2026, 10), SavedGlow.savedElsewhere(YearMonth.of(2026, 12), now = 2_000))
        assertNull(SavedGlow.savedElsewhere(YearMonth.of(2026, 10), now = 2_000))
        assertNull(SavedGlow.savedElsewhere(YearMonth.of(2026, 12), now = 1_000 + SavedGlow.SHORT_MS + 1))
    }

    @Test fun theSummaryGlowsOnlyWhatAnEditChanged() {
        val before = mapOf("Amount" to "22000", "Note" to "Thali")
        assertEquals(emptySet<String>(), SavedGlow.changedOnSummary("e1", before, now = 0))
        SavedGlow.mark("e1", "2026-12-12", now = 10)
        assertEquals(setOf("Note"), SavedGlow.changedOnSummary("e1", before + ("Note" to "Dosa"), now = 20))
    }
}
