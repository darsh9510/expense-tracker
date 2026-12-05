package com.darsh.expensetracker.feature.splits

import com.darsh.expensetracker.feature.splits.domain.DebtDirection
import com.darsh.expensetracker.feature.splits.domain.Settle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The settle up rules from specs/v0.3/3.8-settle-up.md that need no database. */
class SettleTest {
    @Test fun theDirectionAndAmountFollowTheBalance() {
        val f = Settle.start("rahul", 1_250_00, "2026-12-05", "upi")
        assertEquals(DebtDirection.IN, f.direction)
        assertEquals("1250", f.amountText)
        assertEquals(DebtDirection.OUT, Settle.start("priya", -300_50, "2026-12-05", "cash").direction)
        assertEquals("300.50", Settle.start("priya", -300_50, "2026-12-05", "cash").amountText)
    }

    @Test fun aPartialPaymentLowersWhatTheyOwe() {
        val f = Settle.start("rahul", 1_250_00, "2026-12-05", "upi").copy(amountText = "500")
        assertEquals(750_00L, Settle.after(1_250_00, f))
        assertEquals("Rahul paid ₹500 · Rahul now owes you ₹750", Settle.confirmation("Rahul", f, 750_00))
        assertNull(Settle.overpayWarning("Rahul", 1_250_00, f))
    }

    @Test fun payingWhatYouOweSettlesIt() {
        val f = Settle.start("priya", -300_00, "2026-12-05", "cash")
        assertEquals(0L, Settle.after(-300_00, f))
        assertEquals("You paid Priya ₹300 · All settled", Settle.confirmation("Priya", f, 0))
    }

    @Test fun payingMoreThanIsOwedWarnsFirst() {
        val f = Settle.start("rahul", 1_000_00, "2026-12-05", "upi").copy(amountText = "1200")
        assertEquals("You will then owe Rahul ₹200.", Settle.overpayWarning("Rahul", 1_000_00, f))
        val g = Settle.start("priya", -300_00, "2026-12-05", "cash").copy(amountText = "500")
        assertEquals("Priya will then owe you ₹200.", Settle.overpayWarning("Priya", -300_00, g))
    }

    @Test fun anAmountAndAnAccountAreNeeded() {
        val f = Settle.start("rahul", 0, "2026-12-05", null)
        assertEquals("Enter an amount.", Settle.error(f))
        assertEquals("Pick the account the money came into.", Settle.error(f.copy(amountText = "100")))
    }
}
