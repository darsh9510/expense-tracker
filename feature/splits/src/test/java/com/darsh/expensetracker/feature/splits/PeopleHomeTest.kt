package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.People
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import org.junit.Assert.assertEquals
import org.junit.Test

/** Spec 11.2: the People card on Home. */
class PeopleHomeTest {
    private fun p(id: String, balance: Long, archived: Boolean = false) = PersonItem(id, id, null, null, archived, balance, 1)

    @Test fun totalsAndTheTopThreeByAmount() {
        val s = People.homeSummary(listOf(p("a", 500_00), p("b", -200_00), p("c", 0), p("d", 900_00), p("e", -1_000_00), p("f", 100_00)))
        assertEquals(1_500_00, s.owedToYouPaise)
        assertEquals(1_200_00, s.youOwePaise)
        assertEquals(listOf("e", "d", "a"), s.top.map { it.id })
    }

    @Test fun settledPeopleAreLeftOut() {
        val s = People.homeSummary(listOf(p("a", 0), p("b", 0, archived = true)))
        assertEquals(0L, s.owedToYouPaise)
        assertEquals(0L, s.youOwePaise)
        assertEquals(emptyList<PersonItem>(), s.top)
    }
}
