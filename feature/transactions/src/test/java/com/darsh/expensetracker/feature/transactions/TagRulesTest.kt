package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.TagItem
import com.darsh.expensetracker.feature.transactions.domain.TagRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Checks from specs/v0.2/2.3-tags.md that need no database. */
class TagRulesTest {
    private val tags = listOf(TagItem("1", "Goa", null, false), TagItem("2", "office", null, false), TagItem("3", "Goa trip", null, false))

    @Test fun typingGoaWhenGoaExistsPicksTheExistingTag() {
        assertEquals("1", TagRules.existing("goa", tags)?.id)
        assertEquals("1", TagRules.existing("  GOA ", tags)?.id)
        assertNull(TagRules.existing("goan", tags))
    }

    @Test fun namesAreTrimmedAndCaseInsensitive() {
        assertEquals("Goa trip", TagRules.clean("  Goa   trip "))
        assertNotNull(TagRules.nameError("goa ", tags))
        assertNull(TagRules.nameError("Goa", tags, exceptId = "1"))
        assertNotNull(TagRules.nameError("  ", tags))
    }

    @Test fun suggestionsPutNamesStartingWithTheTextFirst() {
        assertEquals(listOf("Goa", "Goa trip"), TagRules.suggestions("go", tags).map { it.name })
        assertEquals(listOf("office"), TagRules.suggestions("fic", tags).map { it.name })
        assertEquals(emptyList<TagItem>(), TagRules.suggestions(" ", tags))
    }
}
