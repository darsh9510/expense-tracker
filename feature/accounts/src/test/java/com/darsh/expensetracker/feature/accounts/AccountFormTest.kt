package com.darsh.expensetracker.feature.accounts

import com.darsh.expensetracker.feature.accounts.domain.AccountForm
import com.darsh.expensetracker.feature.accounts.domain.AccountType
import com.darsh.expensetracker.feature.accounts.domain.BalanceDisplay
import com.darsh.expensetracker.feature.accounts.domain.Reorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks from specs/v0.2/2.1-accounts.md for the add and edit form. */
class AccountFormTest {
    private val day = "2026-12-05"

    @Test fun nameIsRequired() =
        assertTrue(AccountForm(name = "  ", openingDate = day).validate() is AccountForm.Result.Invalid)

    @Test fun nameIsTrimmed() =
        assertEquals(AccountForm.Result.Valid("HDFC", 0), AccountForm(name = " HDFC ", openingDate = day).validate())

    @Test fun openingBalanceIsParsedToPaise() =
        assertEquals(
            AccountForm.Result.Valid("Cash", 1_250_50),
            AccountForm(name = "Cash", type = AccountType.CASH, openingBalanceText = "1,250.50", openingDate = day).validate(),
        )

    @Test fun badOpeningBalanceIsRefused() =
        assertTrue(AccountForm(name = "Cash", openingBalanceText = "12.345", openingDate = day).validate() is AccountForm.Result.Invalid)

    @Test fun creditCardOpeningBalanceIsMoneyOwed() =
        assertEquals(
            AccountForm.Result.Valid("Amazon Pay ICICI", -12_400_00),
            AccountForm(name = "Amazon Pay ICICI", type = AccountType.CREDIT_CARD, openingBalanceText = "12400", openingDate = day).validate(),
        )

    @Test fun cardOwingShowsOwedInRed() {
        val shown = BalanceDisplay.show(AccountType.CREDIT_CARD, -12_400_00)
        assertEquals("Owed ₹12,400", shown.text)
        assertTrue(shown.isNegative)
    }

    @Test fun positiveBankBalanceShowsNormally() {
        val shown = BalanceDisplay.show(AccountType.BANK, 1_300_00)
        assertEquals("₹1,300", shown.text)
        assertFalse(shown.isNegative)
    }

    @Test fun savedFormRoundTrips() {
        val form = AccountForm.fromSaved("Card", AccountType.CREDIT_CARD, "CreditCard", "#C62828", -12_400_50, day)
        assertEquals("12400.50", form.openingBalanceText)
        assertEquals(AccountForm.Result.Valid("Card", -12_400_50), form.validate())
    }

    @Test fun reorderMovesUpAndDown() {
        assertEquals(listOf("b", "a", "c"), Reorder.move(listOf("a", "b", "c"), "b", up = true))
        assertEquals(listOf("a", "c", "b"), Reorder.move(listOf("a", "b", "c"), "b", up = false))
        assertEquals(listOf("a", "b", "c"), Reorder.move(listOf("a", "b", "c"), "a", up = true))
    }

    // ----- Spec 4.2: a card's cycle -----

    private fun card(statement: String, due: String, limit: String = "") = AccountForm(
        name = "HDFC card", type = AccountType.CREDIT_CARD, openingDate = day,
        statementDayText = statement, dueDayText = due, limitText = limit,
    )

    @Test fun cardDaysAndLimitAreSaved() =
        assertEquals(
            AccountForm.Result.Valid("HDFC card", 0, AccountForm.Cycle(28, 18, 1_00_000_00)),
            card("28", "18", "1,00,000").validate(),
        )

    @Test fun cardWithoutDaysHasNoCycle() =
        assertEquals(AccountForm.Result.Valid("HDFC card", 0, null), card("", "").validate())

    @Test fun oneDayWithoutTheOtherIsAnError() =
        assertTrue(card("28", "").validate() is AccountForm.Result.Invalid)

    @Test fun dayAbove31IsAnError() =
        assertTrue(card("32", "18").validate() is AccountForm.Result.Invalid)

    @Test fun cycleIsIgnoredForOtherTypes() =
        assertEquals(AccountForm.Result.Valid("HDFC", 0), card("28", "18").copy(name = "HDFC", type = AccountType.BANK).validate())

    @Test fun savedCycleFillsTheForm() {
        val f = AccountForm.fromSaved("HDFC card", AccountType.CREDIT_CARD, "", "", 0, day, AccountForm.Cycle(28, 18, 50_000_00))
        assertEquals("28", f.statementDayText)
        assertEquals("18", f.dueDayText)
        assertEquals("50000.00", f.limitText)
    }
}
