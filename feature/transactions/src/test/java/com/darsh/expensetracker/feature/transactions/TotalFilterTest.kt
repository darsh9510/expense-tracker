package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import com.darsh.expensetracker.feature.transactions.domain.TotalFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec 10.4 item 5: tapping Spent or Income on Entries shows the entries behind that total. */
class TotalFilterTest {
    private fun row(id: String, type: String, share: Long, refundOf: String? = null, direction: String? = null) = EntryRow(
        id = id, type = type, amountPaise = share, mySharePaise = share, date = "2026-12-05", time = null, note = null,
        refundOfId = refundOf, categoryId = "cat_food", categoryName = "Food", subcategoryName = null, categoryIcon = null,
        categoryColor = null, accountName = "HDFC", toAccountName = null, direction = direction,
    )

    private val month = listOf(
        row("lunch", "EXPENSE", 450_00),
        row("rent", "EXPENSE", 20_000_00),
        row("lunch-back", "REFUND", 150_00, refundOf = "lunch"),
        row("cashback", "REFUND", 50_00),
        row("salary", "INCOME", 60_000_00),
        row("to-savings", "TRANSFER", 5_000_00),
        row("lent", "DEBT", 1_000_00, direction = "OUT"),
    )

    @Test fun `spent shows expenses and the refunds that lower them, adding up to spent`() {
        val shown = EntryList.filtered(month, TotalFilter.SPENT)
        assertEquals(listOf("lunch", "rent", "lunch-back"), shown.map { it.id })
        val refunds = shown.filter { it.isRefund }
        assertEquals(EntryList.summary(month, refunds).spentPaise, shown.filter { !it.isRefund }.sumOf { it.mySharePaise } - refunds.sumOf { it.mySharePaise })
    }

    @Test fun `income shows income and standalone cashback, adding up to income`() {
        val shown = EntryList.filtered(month, TotalFilter.INCOME)
        assertEquals(listOf("cashback", "salary"), shown.map { it.id })
        assertEquals(EntryList.summary(month).incomePaise, shown.sumOf { it.mySharePaise })
    }

    @Test fun `no filter shows everything`() {
        assertEquals(month, EntryList.filtered(month, null))
    }

    @Test fun `transfers loans and settle ups never show under spent or income`() {
        listOf(TotalFilter.SPENT, TotalFilter.INCOME).forEach { f ->
            assertTrue(EntryList.filtered(month, f).none { it.type == "TRANSFER" || it.type == "DEBT" })
        }
    }

    /** Spec 21.3. */
    @Test fun `transfers shows only transfers, not loans or settle ups`() {
        assertEquals(listOf("to-savings"), EntryList.filtered(month, TotalFilter.TRANSFERS).map { it.id })
    }

    @Test fun `tapping the same total again turns the filter off`() {
        assertEquals(null, TotalFilter.tap(TotalFilter.SPENT, TotalFilter.SPENT))
        assertEquals(TotalFilter.INCOME, TotalFilter.tap(TotalFilter.SPENT, TotalFilter.INCOME))
        assertEquals(TotalFilter.SPENT, TotalFilter.tap(null, TotalFilter.SPENT))
    }
}
