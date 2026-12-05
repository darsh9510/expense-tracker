package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.TemplateItem
import com.darsh.expensetracker.feature.transactions.domain.Templates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The template rules from specs/v0.2/2.8-templates.md that need no database. */
class TemplatesTest {
    private val metro = EntryDraft(
        type = EntryType.EXPENSE, amountPaise = 40_00, categoryId = "cat_transport", subcategoryId = "cat_transport_metro_and_bus",
        accountId = "cash", toAccountId = null, note = null, tags = emptyList(),
    )
    private val live = setOf("cat_transport", "cat_transport_metro_and_bus")

    @Test fun tappingMetroFillsTransportMetroFortyRupeesAndCash() {
        val f = Templates.fill(metro, "2026-12-05", "09:15", setOf("cash", "hdfc"), live)
        assertEquals(EntryType.EXPENSE, f.type)
        assertEquals("cat_transport", f.categoryId)
        assertEquals("cat_transport_metro_and_bus", f.subcategoryId)
        assertEquals("40", f.amountText)
        assertEquals("cash", f.accountId)
        assertEquals("2026-12-05", f.date)
        assertTrue(f.validate() is EntryForm.Result.Valid)
    }

    @Test fun aTemplateWithoutAnAmountLeavesItToType() {
        val f = Templates.fill(metro.copy(amountPaise = null), "2026-12-05", null, setOf("cash"), live)
        assertEquals("", f.amountText)
        assertEquals("Enter an amount.", (f.validate() as EntryForm.Result.Invalid).message)
    }

    @Test fun anArchivedAccountOrCategoryIsLeftEmptyToPickAgain() {
        val noCash = Templates.fill(metro, "2026-12-05", null, setOf("hdfc"), live)
        assertNull(noCash.accountId)
        assertEquals("cat_transport", noCash.categoryId)
        val noCategory = Templates.fill(metro, "2026-12-05", null, setOf("cash"), emptySet())
        assertNull(noCategory.categoryId)
        assertNull(noCategory.subcategoryId)
        val noSub = Templates.fill(metro, "2026-12-05", null, setOf("cash"), setOf("cat_transport"))
        assertEquals("cat_transport", noSub.categoryId)
        assertNull(noSub.subcategoryId)
    }

    @Test fun theMostUsedTemplatesComeFirst() {
        val list = listOf(
            TemplateItem("a", "Metro ₹40", metro, useCount = 3, sortOrder = 0),
            TemplateItem("b", "Chai ₹20", metro, useCount = 9, sortOrder = 1),
            TemplateItem("c", "DMart", metro, useCount = 3, sortOrder = 2),
            TemplateItem("d", "Rent", metro, useCount = 0, sortOrder = 3),
        )
        assertEquals(listOf("b", "a", "c", "d"), Templates.ordered(list).map { it.id })
    }

    @Test fun aFormBecomesATemplateWithoutItsDate() {
        val form = EntryForm(
            type = EntryType.EXPENSE, amountText = "", categoryId = "cat_food", subcategoryId = "cat_food_groceries",
            accountId = "hdfc", date = "2026-12-05", note = "  Groceries at DMart ", tags = listOf("home", "Home"),
        )
        val d = Templates.draftOf(form)
        assertNull(d.amountPaise)
        assertEquals("Groceries at DMart", d.note)
        assertEquals(listOf("home"), d.tags)
        assertNull(d.toAccountId)
    }

    @Test fun theSuggestedNameUsesTheNoteOrSubcategoryAndTheAmount() {
        assertEquals("Metro and bus ₹40", Templates.suggestedName(metro, "Transport", "Metro and bus"))
        assertEquals("Groceries at DMart", Templates.suggestedName(metro.copy(amountPaise = null, note = "Groceries at DMart"), "Food", "Groceries"))
        assertEquals("Transport ₹40", Templates.suggestedName(metro.copy(subcategoryId = null), "Transport", null))
    }

    @Test fun namesMustBeFilledAndDifferent() {
        assertEquals("Give the template a name.", Templates.nameError("  ", emptyList()))
        assertEquals("You already have a template called \"metro ₹40\".", Templates.nameError("metro ₹40", listOf("Metro ₹40")))
        assertNull(Templates.nameError("Metro ₹40", listOf("Chai")))
    }
}
