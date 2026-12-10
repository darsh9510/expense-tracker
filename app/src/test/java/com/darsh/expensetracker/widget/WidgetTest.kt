package com.darsh.expensetracker.widget

import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDateTime

/** Checks from specs/v0.9/9.2-widget.md. */
class WidgetTest {
    private fun row(id: String, date: String, amount: Long, share: Long = amount, type: String = "EXPENSE", refundOf: String? = null) = EntryRow(
        id = id, type = type, amountPaise = amount, mySharePaise = share, date = date, time = null, note = null, refundOfId = refundOf,
        categoryId = "food", categoryName = "Food", subcategoryName = null, categoryIcon = null, categoryColor = null, accountName = "Cash", toAccountName = null,
    )

    @Test fun sameRulesAsHome() {
        val month = listOf(
            row("a", "2026-12-10", 300_00),
            // A ₹600 bill split three ways counts as ₹200.
            row("b", "2026-12-04", 600_00, share = 200_00),
            row("c", "2026-12-02", 3_500_00),
            row("t", "2026-12-10", 1_000_00, type = "TRANSFER"),
            row("i", "2026-12-01", 50_000_00, type = "INCOME"),
        )
        val n = WidgetNumbers.of(month, emptyList(), "2026-12-10", safePaise = 12_000_00, hasAccounts = true)
        assertEquals(300_00L, n.todayPaise)
        assertEquals(4_000_00L, n.monthPaise)
    }

    @Test fun refundsLowerSpending() {
        val month = listOf(row("a", "2026-12-10", 500_00))
        val refunds = listOf(row("r", "2026-12-11", 200_00, type = "REFUND", refundOf = "a"))
        val n = WidgetNumbers.of(month, refunds, "2026-12-10", null, true)
        assertEquals(300_00L, n.todayPaise)
        assertEquals(300_00L, n.monthPaise)
    }

    @Test fun shortenedAmounts() {
        assertEquals("₹1,200", WidgetText.amount(120000, hide = false))
        assertEquals("₹1.2L", WidgetText.amount(1_23_45_600, hide = false))
    }

    @Test fun hideAmountsShowsNoNumber() {
        val lines = WidgetText.lines(WidgetNumbers(300_00, 4_000_00, -1_500_00, true), hide = true)
        assertEquals(3, lines.size)
        assertFalse(lines.any { line -> line.any { it.isDigit() } })
    }

    @Test fun nothingTodayAndNoAccounts() {
        assertEquals("₹0 today", WidgetText.lines(WidgetNumbers(0, 0, null, true), hide = false).first())
        assertEquals("Tap + to add your first expense", WidgetText.lines(WidgetNumbers(0, 0, null, false), hide = false).single())
    }

    @Test fun eachAccountsBalanceInTheAccountsScreensOrder() {
        val accounts = listOf(WidgetAccount("HDFC", 42_000_00, false), WidgetAccount("Amex", -4_200_00, true), WidgetAccount("Cash", 1_200_00, false))
        val n = WidgetNumbers.of(emptyList(), emptyList(), "2026-12-10", null, true, accounts)
        assertEquals(listOf("HDFC", "Amex", "Cash"), n.accounts.map { it.name })
        assertEquals("₹42,000", WidgetText.balance(n.accounts[0], hide = false))
        assertEquals("Owed ₹4,200", WidgetText.balance(n.accounts[1], hide = false))
        assertEquals(WidgetText.HIDDEN, WidgetText.balance(n.accounts[1], hide = true))
    }

    @Test fun backgroundChoices() {
        assertEquals(WidgetBackground.SOLID, WidgetBackground.of("anything else"))
        assertEquals(0f, WidgetBackground.of("clear").alpha)
        assertEquals(listOf("Solid", "See-through", "Clear"), WidgetBackground.entries.map { it.label })
    }

    @Test fun safeToSpendBelowZeroHasAMinus() {
        assertEquals("−₹1,500 safe to spend", WidgetText.lines(WidgetNumbers(0, 0, -1_500_00, true), hide = false).last())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun addingAnEntryAsksTheWidgetToRefresh() = runTest {
        val changes = MutableStateFlow<Any>(listOf("a"))
        var refreshes = 0
        val job = launch { WidgetRefresher(changes) { refreshes++ }.run() }
        advanceTimeBy(WidgetRefresher.DEBOUNCE_MS + 1)
        assertEquals(1, refreshes)
        changes.value = listOf("a", "new entry")
        advanceTimeBy(WidgetRefresher.DEBOUNCE_MS + 1)
        assertEquals(2, refreshes)
        job.cancel()
    }

    @Test fun midnightRedrawIsJustAfterMidnight() {
        assertEquals(60_000L, WidgetMidnight.delayMs(LocalDateTime.of(2026, 12, 10, 0, 0)) - 24 * 3_600_000L)
        assertEquals(2 * 60_000L, WidgetMidnight.delayMs(LocalDateTime.of(2026, 12, 10, 23, 59)))
    }
}
