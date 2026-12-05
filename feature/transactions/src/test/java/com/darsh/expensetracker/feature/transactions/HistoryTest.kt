package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntrySnapshot
import com.darsh.expensetracker.feature.transactions.domain.History
import com.darsh.expensetracker.feature.transactions.domain.HistoryAction
import com.darsh.expensetracker.feature.transactions.domain.HistoryVersion
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks from specs/v0.2/2.9-edit-history.md that need no database. */
class HistoryTest {
    private val names = mapOf("cash" to "Cash", "bank" to "Bank", "cat_food" to "Food", "cat_travel" to "Travel")
    private val name: (String?) -> String = { id -> id?.let { names[it] ?: it } ?: "none" }

    private val v1 = EntrySnapshot("EXPENSE", 250_00, "2026-12-05", "09:30", "cash", null, "cat_food", null, null, null, listOf("goa"))

    @Test fun editingTheAmountTwiceShowsThreeVersionsWithTheRightDifferences() {
        val v2 = v1.copy(amountPaise = 280_00)
        val v3 = v2.copy(amountPaise = 300_00)
        val t = History.timeline(
            listOf(HistoryVersion(1, HistoryAction.CREATE, 1, v1), HistoryVersion(2, HistoryAction.EDIT, 2, v2), HistoryVersion(3, HistoryAction.EDIT, 3, v3)),
            name,
        )
        assertEquals(listOf(3, 2, 1), t.map { it.first.version })
        assertEquals(listOf("Amount ₹280 → ₹300"), t[0].second)
        assertEquals(listOf("Amount ₹250 → ₹280"), t[1].second)
        assertEquals(emptyList<String>(), t[2].second)
    }

    @Test fun everyKindOfChangeIsDescribed() {
        val after = v1.copy(date = "2026-12-06", time = null, accountId = "bank", categoryId = "cat_travel", note = "cab", tags = listOf("goa", "office"))
        assertEquals(
            listOf(
                "Date 5 Dec 2026 → 6 Dec 2026",
                "Time 9:30 AM → none",
                "Account Cash → Bank",
                "Category Food → Travel",
                "Note added: \"cab\"",
                "Tags goa → goa, office",
            ),
            History.changes(v1, after, name),
        )
    }

    @Test fun aSnapshotBecomesAFormForRestoring() {
        val f = v1.toForm()
        assertEquals("250", f.amountText)
        assertEquals("cash", f.accountId)
        assertEquals(listOf("goa"), f.tags)
    }
}
