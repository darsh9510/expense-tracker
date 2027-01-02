package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Search
import com.darsh.expensetracker.feature.transactions.domain.SearchForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The search rules from specs/v0.2/2.12-search.md that need no database. */
class SearchRulesTest {

    @Test fun wordsBecomePrefixMatchesInAnyOrder() {
        assertEquals("dmart*", Search.ftsQuery("DMart"))
        assertEquals("d* mart* groc*", Search.ftsQuery("  D-Mart, groc "))
    }

    @Test fun searchOperatorsAndQuotesCannotBreakTheQuery() {
        assertEquals("a* not* b*", Search.ftsQuery("a NOT \"b\""))
        assertEquals("x*", Search.ftsQuery("x -( * )"))
    }

    @Test fun noWordsStillGivesAValidQuery() {
        assertTrue(Search.ftsQuery("₹ -- ").isNotBlank())
    }

    @Test fun likeTakesWildcardsLiterally() {
        assertEquals("%50\\% off%", Search.likePattern(" 50% off "))
        assertEquals("%a\\_b%", Search.likePattern("a_b"))
    }

    @Test fun anAmountInTheTextBoxIsAlsoSearchedExactly() {
        assertEquals(500_00L, Search.amountOf("500"))
        assertEquals(1_250_50L, Search.amountOf("₹1,250.50"))
        assertNull(Search.amountOf("dmart"))
        assertNull(Search.amountOf("dmart 500"))
    }

    @Test fun badFiltersAreExplained() {
        assertEquals("Enter a valid amount in From.", Search.filterError(SearchForm(minText = "abc")))
        assertEquals("The From amount is more than To.", Search.filterError(SearchForm(minText = "500", maxText = "100")))
        assertEquals(
            "The From date is after To.",
            Search.filterError(SearchForm(fromDate = LocalDate.of(2026, 10, 31), toDate = LocalDate.of(2026, 10, 1))),
        )
        assertNull(Search.request(SearchForm(minText = "500", maxText = "100")))
    }

    @Test fun anEmptyFormSearchesNothing() {
        assertNull(Search.request(SearchForm()))
        assertNull(Search.request(SearchForm(text = "   ")))
    }

    @Test fun filtersAloneSearchWithoutText() {
        val r = Search.request(SearchForm(minText = "100", maxText = "500", type = EntryType.EXPENSE))
        assertNotNull(r)
        assertFalse(r!!.hasText)
        assertEquals(100_00L, r.minPaise)
        assertEquals(500_00L, r.maxPaise)
        assertEquals("EXPENSE", r.type)
    }

    private fun row(id: String, type: String, paise: Long, date: String) = EntryRow(
        id, type, paise, paise, date, null, null, null, null, null, null, null, null, null, null,
    )

    @Test fun resultsAreGroupedByMonthAndTheTotalsAddUp() {
        val rows = listOf(
            row("a", "EXPENSE", 250_00, "2026-11-03"),
            row("b", "INCOME", 1_000_00, "2026-11-01"),
            row("c", "EXPENSE", 120_50, "2026-10-30"),
            row("d", "TRANSFER", 5_000_00, "2026-10-12"),
            row("e", "REFUND", 20_00, "2026-10-02"),
        )
        val res = Search.results(rows)
        assertEquals(listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10)), res.months.map { it.month })
        assertEquals(250_00L, res.months[0].spentPaise)
        assertEquals(1_000_00L, res.months[0].receivedPaise)
        assertEquals(120_50L, res.months[1].spentPaise)
        assertEquals(20_00L, res.months[1].receivedPaise)
        // Spec check: the total matches adding the results by hand.
        assertEquals(250_00L + 120_50L, res.spentPaise)
        assertEquals(1_000_00L + 20_00L, res.receivedPaise)
        assertEquals(5, res.count)
    }

    /** Spec 21.4. */
    @Test fun accountsCountAsAFilterAndClearLeavesTheWords() {
        val form = SearchForm(text = "chai", type = EntryType.TRANSFER, accountIds = setOf("b", "a"))
        assertEquals(true, SearchForm(accountIds = setOf("a")).hasFilters)
        assertEquals(listOf("a", "b"), Search.request(form)!!.accountIds)
        assertEquals(SearchForm(text = "chai"), form.withoutFilters())
    }

    @Test fun theFiltersReadAsOneLine() {
        val names = mapOf("a" to "SBI Savings", "b" to "HDFC Salary")
        assertEquals("", Search.filterWords(SearchForm(text = "chai"), names))
        assertEquals("Transfer · HDFC Salary, SBI Savings", Search.filterWords(SearchForm(type = EntryType.TRANSFER, accountIds = setOf("a", "b")), names))
        assertEquals("From 1 Oct 2026", Search.filterWords(SearchForm(fromDate = LocalDate.of(2026, 10, 1)), names))
        assertEquals("Up to 31 Oct 2026", Search.filterWords(SearchForm(toDate = LocalDate.of(2026, 10, 31)), names))
    }
}
