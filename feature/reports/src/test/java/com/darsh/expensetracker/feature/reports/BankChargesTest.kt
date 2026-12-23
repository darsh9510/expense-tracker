package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.BankChargesLine
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Spec 18.4: Reports' Bank charges line. */
class BankChargesTest {
    private var n = 0
    private fun e(paise: Long, tags: Set<String>, type: String = "EXPENSE", refundOf: String? = null) =
        ReportEntry("e${n++}", type, paise, paise, "2027-01-05", "2027-01-05", refundOf, "fees", null, "a", null, null, tagIds = tags)

    @Test fun addsUpOnlyTaggedEntriesLessTheirRefunds() {
        val list = listOf(
            e(500_00, setOf("bank")), e(740_00, setOf("bank", "card")), e(1_000_00, setOf("food")),
            e(100_00, setOf("bank"), type = "REFUND", refundOf = "e0"),
        )
        val line = BankChargesLine.of(list, "bank")!!
        assertEquals(1_140_00, line.totalPaise)
        assertEquals(2, line.count)
        assertEquals("Bank charges ₹1,140 · 2 entries", line.text)
    }

    @Test fun noChargesNoLine() {
        assertNull(BankChargesLine.of(listOf(e(500_00, setOf("food"))), "bank"))
        assertNull(BankChargesLine.of(listOf(e(500_00, setOf("bank"))), null))
    }

    @Test fun findsTheTagByName() {
        assertEquals("t2", BankChargesLine.tagId(listOf("t1" to "Goa", "t2" to "bank charge")))
        assertNull(BankChargesLine.tagId(listOf("t1" to "Goa")))
    }
}
