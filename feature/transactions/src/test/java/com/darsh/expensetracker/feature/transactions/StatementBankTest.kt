package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.StatementBank
import com.darsh.expensetracker.feature.transactions.domain.StatementColumns
import com.darsh.expensetracker.feature.transactions.domain.StatementFile
import com.darsh.expensetracker.feature.transactions.domain.StatementLayout
import com.darsh.expensetracker.feature.transactions.domain.StatementMemory
import com.darsh.expensetracker.feature.transactions.domain.StatementRead
import com.darsh.expensetracker.feature.transactions.domain.StatementRows
import com.darsh.expensetracker.feature.transactions.domain.StatementTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Spec 16.3 checks. The sample files in test/resources/statements are made up (see make-samples.py.txt there),
 * never real statements: the repository is public.
 */
class StatementBankTest {
    private fun bytes(name: String) = javaClass.getResourceAsStream("/statements/$name")!!.readBytes()
    private fun table(r: StatementRead) = (r as StatementRead.Read).table
    private fun lines(t: StatementTable, bank: StatementBank) = StatementRows.lines(t, bank.layout(t)!!)

    @Test fun hdfcOldExcelWithManySharedTexts() {
        val t = table(StatementFile.read(bytes("hdfc.xls")))
        assertEquals("Date", t.header[0])
        assertTrue(StatementBank.HDFC.matches(t.header))
        assertFalse(StatementBank.SBI.matches(t.header))
        val l = lines(t, StatementBank.HDFC)
        // The row of stars under the column names is no payment.
        assertEquals(3 + 700, l.size)
        assertEquals(LocalDate.of(2026, 11, 1), l[0].date)
        assertEquals("UPI-CHAI STALL-PAYTM ₹ test", l[0].description)
        assertEquals(6000L, l[0].paise); assertFalse(l[0].moneyIn)
        assertEquals(10000000L, l[1].paise); assertTrue(l[1].moneyIn)
        assertEquals(305495L, l[2].paise)
        // Texts past the first shared-strings record (CONTINUE) are read whole.
        assertTrue(l.last().description.startsWith("UPI-SHOP NUMBER 0699-"))
        assertEquals((10 + 699) * 100L, l.last().paise)
    }

    @Test fun iciciOldExcel() {
        val t = table(StatementFile.read(bytes("icici.xls")))
        assertTrue(StatementBank.ICICI.matches(t.header))
        val layout = StatementBank.ICICI.layout(t)!!
        assertEquals("Transaction Date", layout.date)
        assertEquals("Transaction Remarks", layout.description)
        val l = StatementRows.lines(t, layout)
        // The third sample row's formulas carry no saved results (the sample maker doesn't work them out), so it has no amount.
        assertEquals(2, l.size)
        assertEquals("UPI/123/SWIGGY/food", l[0].description)
        assertEquals(47500L, l[0].paise)
        assertTrue(l[1].moneyIn); assertEquals(5000000L, l[1].paise)
    }

    @Test fun sbiLockedExcelNeedsItsPassword() {
        val b = bytes("sbi-locked.xlsx")
        assertEquals(StatementRead.Locked, StatementFile.read(b))
        assertEquals(StatementRead.WrongPassword, StatementFile.read(b, "wrong"))
        val t = table(StatementFile.read(b, "test1234"))
        assertTrue(StatementBank.SBI.matches(t.header))
        val l = lines(t, StatementBank.SBI)
        assertEquals(2, l.size)
        assertEquals(LocalDate.of(2026, 12, 3), l[0].date)
        assertEquals("TO TRANSFER-UPI/DR/1234/TEA SHOP", l[0].description)
        assertEquals(18000L, l[0].paise)
        assertTrue(l[1].moneyIn)
    }

    @Test fun sbiOlderTabTextAndHdfcDelimited() {
        val sbi = "Account Name\t:\tMR TEST\n\nTxn Date\tValue Date\tDescription\tRef No./Cheque No.\tDebit\tCredit\tBalance\n" +
            "1 Dec 2026\t1 Dec 2026\tTO TRANSFER-UPI/DR/TEA\t\t20.00\t\t1,980.00\n2 Dec 2026\t2 Dec 2026\tBY TRANSFER-NEFT\t\t\t500.00\t2,480.00\n"
        val t = table(StatementFile.read(sbi.toByteArray()))
        assertTrue(StatementBank.SBI.matches(t.header))
        val l = lines(t, StatementBank.SBI)
        assertEquals(listOf(2000L, 50000L), l.map { it.paise })
        assertEquals(LocalDate.of(2026, 12, 2), l[1].date)

        val hdfc = "Date ,Narration ,Value Dat ,Debit Amount ,Credit Amount ,Chq/Ref Number ,Closing Balance\n" +
            " 01/12/26 ,UPI-SHOP ,01/12/26 ,120.00 ,0.00 ,0000001 ,880.00\n 02/12/26 ,NEFT-IN ,02/12/26 ,0.00 ,300.00 ,0000002 ,1180.00\n"
        val h = table(StatementFile.read(hdfc.toByteArray()))
        assertTrue(StatementBank.HDFC.matches(h.header))
        val hl = lines(h, StatementBank.HDFC)
        assertEquals(listOf(12000L, 30000L), hl.map { it.paise })
        assertEquals(listOf(false, true), hl.map { it.moneyIn })
    }

    @Test fun pnbAndIciciMobile() {
        val pnb = "Txn No.,Txn Date,Description,Branch Name,Cheque No.,Dr Amount,Cr Amount,Balance\n" +
            "S1,05/12/2026,UPI/DR/SHOP,MAIN,,199.50,,800.50 Cr.\nS2,06/12/2026,UPI/CR/FRIEND,MAIN,,,80.00,880.50 Cr.\n"
        val p = table(StatementFile.read(pnb.toByteArray()))
        assertTrue(StatementBank.PNB.matches(p.header))
        assertEquals(listOf(19950L, 8000L), lines(p, StatementBank.PNB).map { it.paise })

        val imobile = "DATE,MODE,PARTICULARS,DEPOSITS,WITHDRAWALS,BALANCE\n05-12-2026,UPI,SWIGGY,0,475.00,525.00\n06-12-2026,NEFT,SALARY,50000,0,50525.00\n"
        val i = table(StatementFile.read(imobile.toByteArray()))
        assertTrue(StatementBank.ICICI.matches(i.header))
        val il = lines(i, StatementBank.ICICI)
        assertEquals(listOf(47500L, 5000000L), il.map { it.paise })
        assertEquals(listOf(false, true), il.map { it.moneyIn })
    }

    @Test fun webPageExcel() {
        val html = "<html><body><table><tr><td>Statement</td></tr>" +
            "<tr><th>Date</th><th>Narration</th><th>Withdrawal Amt.</th><th>Deposit Amt.</th></tr>" +
            "<tr><td>01/12/26</td><td>TEA &amp; SNACKS</td><td>1,234.50</td><td></td></tr></table></body></html>"
        val t = table(StatementFile.read(html.toByteArray()))
        val l = lines(t, StatementBank.HDFC)
        assertEquals("TEA & SNACKS", l.single().description)
        assertEquals(123450L, l.single().paise)
    }

    @Test fun aFileFromAnotherBankDoesNotMatch() {
        val t = StatementTable(listOf("Date", "Narration", "Withdrawal Amt.", "Deposit Amt."), emptyList())
        assertNull(StatementBank.SBI.layout(t))
        assertNotNull(StatementBank.HDFC.layout(t))
    }

    @Test fun savedFormatsByName() {
        val all = mapOf(
            "a,b" to StatementMemory(StatementLayout(date = "a", amount = "b"), name = "My payments file"),
            "c,d" to StatementMemory(StatementLayout(date = "c", amount = "d")),
            StatementRows.bankKey(StatementBank.SBI) to StatementMemory(StatementLayout(), oneAccount = "acc"),
        )
        assertEquals(listOf("a,b" to "My payments file"), StatementRows.formats(all))
        assertEquals(all, StatementRows.decode(StatementRows.encode(all)))
        assertEquals("withdrawalamountinr", StatementColumns.key("Withdrawal Amount (INR )"))
    }
}
