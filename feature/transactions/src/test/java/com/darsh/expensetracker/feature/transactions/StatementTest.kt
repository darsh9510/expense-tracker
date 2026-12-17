package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.AmountWay
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.StatementChoice
import com.darsh.expensetracker.feature.transactions.domain.StatementColumns
import com.darsh.expensetracker.feature.transactions.domain.StatementExisting
import com.darsh.expensetracker.feature.transactions.domain.StatementFile
import com.darsh.expensetracker.feature.transactions.domain.StatementLayout
import com.darsh.expensetracker.feature.transactions.domain.StatementMemory
import com.darsh.expensetracker.feature.transactions.domain.StatementRead
import com.darsh.expensetracker.feature.transactions.domain.StatementRows
import com.darsh.expensetracker.feature.transactions.domain.StatementTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Spec 16.1 checks that need no phone. Every sample here is made up: never real statements (the repository is public). */
class StatementTest {
    private fun read(text: String): StatementTable = (StatementFile.read(text.toByteArray()) as StatementRead.Read).table

    private val bankCsv = """
        Account Name :,MR TEST PERSON
        Account Number :,XXXXXXX1234
        Statement From :,01/11/2026 to 30/11/2026

        Txn Date,Value Date,Description,Ref No./Cheque No.,Debit,Credit,Balance
        01/11/2026,01/11/2026,OPENING BALANCE,,,,"10,000.00"
        03/11/2026,03/11/2026,"UPI/CHAI STALL/paytm",123,60.00,,"9,940.00"
        05/11/2026,05/11/2026,UPI/SALARY CO,124,,"1,00,000.00","1,09,940.00"
        07/11/2026,07/11/2026,UPI/RAILWAYS,125,"3,054.95",,"1,06,885.05"
        08/11/2026,08/11/2026,BROKEN ROW,126,abc,,"1,06,885.05"
        ,,Total,,"3,114.95","1,00,000.00",
    """.trimIndent()

    @Test fun bankCsvWithDetailsAboveTheTable() {
        val t = read(bankCsv)
        assertEquals("Txn Date", t.header[0])
        val layout = StatementColumns.guess(t)
        assertEquals("Txn Date", layout.date)
        assertEquals(AmountWay.DEBIT_CREDIT, layout.way)
        assertEquals("Debit", layout.debit)
        assertEquals("Credit", layout.credit)
        assertEquals("Description", layout.description)
        val lines = StatementRows.lines(t, layout)
        // Opening balance and the total row are left out.
        assertEquals(listOf("UPI/CHAI STALL/paytm", "UPI/SALARY CO", "UPI/RAILWAYS", "BROKEN ROW"), lines.map { it.description })
        assertEquals(LocalDate.of(2026, 11, 3), lines[0].date)
        assertEquals(6000L, lines[0].paise); assertFalse(lines[0].moneyIn)
        assertEquals(10000000L, lines[1].paise); assertTrue(lines[1].moneyIn)
        assertEquals(305495L, lines[2].paise)
        assertFalse(lines[3].readable)
    }

    @Test fun amountsAreExactInPaise() {
        assertEquals(305495L, StatementColumns.amount("3,054.95")!!.paise)
        assertEquals(10000000L, StatementColumns.amount("1,00,000.00")!!.paise)
        assertEquals(2000L, StatementColumns.amount("₹20")!!.paise)
        assertEquals(2000L, StatementColumns.amount("Rs. 20")!!.paise)
        StatementColumns.amount("450 Dr")!!.let { assertEquals(45000L, it.paise); assertEquals(-1, it.sign) }
        StatementColumns.amount("450.5 CR")!!.let { assertEquals(45050L, it.paise); assertEquals(1, it.sign) }
        StatementColumns.amount("-60")!!.let { assertEquals(6000L, it.paise); assertEquals(-1, it.sign) }
        StatementColumns.amount("(60.00)")!!.let { assertEquals(6000L, it.paise); assertEquals(-1, it.sign) }
        // Excel can store 3054.95 as 3054.9499999999998.
        assertEquals(305495L, StatementColumns.amount("3054.9499999999998")!!.paise)
        assertNull(StatementColumns.amount("abc"))
        assertEquals("3054.95", StatementColumns.amountText(305495))
        assertEquals("180", StatementColumns.amountText(18000))
        assertEquals("0.05", StatementColumns.amountText(5))
    }

    @Test fun datesInEachFormat() {
        val dec7 = LocalDate.of(2026, 12, 7)
        listOf("2026-12-07", "07/12/2026", "07-12-2026", "07.12.2026", "7/12/26", "07 Dec 2026", "07-Dec-26", "07-DEC-2026",
            "07/12/2026 10:15:00", "2026-12-07T10:15:00", "46363").forEach { assertEquals(it, dec7, StatementColumns.date(it)) }
        // Day first unless that fails for some date and month first reads them all.
        assertFalse(StatementColumns.monthFirst(listOf("07/12/2026", "12/01/2026")))
        assertTrue(StatementColumns.monthFirst(listOf("12/07/2026", "12/25/2026")))
    }

    @Test fun signedAndDrCrAmounts() {
        val t = read("Date,Narration,Amount\n2026-12-01,Shop,-120.50\n2026-12-02,Refund in,+40\n2026-12-03,Card,200 Dr\n")
        val layout = StatementColumns.guess(t)
        assertEquals(AmountWay.SIGNED, layout.way)
        val lines = StatementRows.lines(t, layout)
        assertEquals(listOf(12050L, 4000L, 20000L), lines.map { it.paise })
        assertEquals(listOf(false, true, false), lines.map { it.moneyIn })
    }

    private val ownJson = """
        [
        {"id": "x1", "d": "2026-12-07", "b": "Bank A", "n": "TEA SHOP", "h": "lunc", "a": 180.0, "c": "Food and dining", "k": "k1"},
        {"id": "x2", "d": "2026-12-06", "b": "Bank B", "n": "SOMEONE", "h": "", "a": 3054.95, "c": "Travel", "k": "k2"},
        {"id": "x3", "d": "2026-12-05", "b": "Bank B", "n": "FRIEND", "h": "", "a": 80.0, "c": "Received from people", "k": "k3", "in_": 1},
        {"id": "x4", "d": "2026-12-05", "b": "Bank A", "n": "ME", "h": "", "a": 500, "c": "Own account transfer", "k": "k4"}
        ]
    """.trimIndent()

    @Test fun jsonListLikeDarshsOwnFile() {
        val t = read(ownJson)
        val layout = StatementColumns.guess(t)
        assertEquals("d", layout.date)
        assertEquals(AmountWay.WITH_FLAG, layout.way)
        assertEquals("a", layout.amount)
        assertEquals("in_", layout.flag)
        assertEquals(setOf("1"), layout.inValues)
        assertEquals("n", layout.description)
        assertEquals("h", layout.extra)
        assertEquals("b", layout.account)
        assertEquals("c", layout.category)
        val lines = StatementRows.lines(t, layout)
        assertEquals("TEA SHOP · lunc", lines[0].note)
        assertEquals("SOMEONE", lines[1].note)
        assertEquals(305495L, lines[1].paise)
        assertEquals(listOf(false, false, true, false), lines.map { it.moneyIn })
        assertEquals(listOf("Bank A", "Bank B"), StatementRows.banks(lines))
    }

    @Test fun excelFirstSheet() {
        val shared = "<sst><si><t>Date</t></si><si><t>Particulars</t></si><si><t>Withdrawal</t></si><si><t>Deposit</t></si><si><t>Tea &amp; snacks</t></si></sst>"
        val sheet = """<worksheet><sheetData>
            <row r="1"><c r="A1" t="inlineStr"><is><t>My bank</t></is></c></row>
            <row r="3"><c r="A3" t="s"><v>0</v></c><c r="B3" t="s"><v>1</v></c><c r="C3" t="s"><v>2</v></c><c r="D3" t="s"><v>3</v></c></row>
            <row r="4"><c r="A4"><v>46363</v></c><c r="B4" t="s"><v>4</v></c><c r="C4"><v>3054.9499999999998</v></c></row>
            <row r="5"><c r="A5" t="inlineStr"><is><t>08/12/2026</t></is></c><c r="B5" t="inlineStr"><is><t>Pay</t></is></c><c r="D5"><v>500</v></c></row>
            </sheetData></worksheet>"""
        val bytes = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { z ->
                z.putNextEntry(ZipEntry("xl/sharedStrings.xml")); z.write(shared.toByteArray()); z.closeEntry()
                z.putNextEntry(ZipEntry("xl/worksheets/sheet1.xml")); z.write(sheet.toByteArray()); z.closeEntry()
            }
        }.toByteArray()
        val t = (StatementFile.read(bytes) as StatementRead.Read).table
        val layout = StatementColumns.guess(t)
        assertEquals(AmountWay.DEBIT_CREDIT, layout.way)
        val lines = StatementRows.lines(t, layout)
        assertEquals(2, lines.size)
        assertEquals(LocalDate.of(2026, 12, 7), lines[0].date)
        assertEquals("Tea & snacks", lines[0].description)
        assertEquals(305495L, lines[0].paise)
        assertTrue(lines[1].moneyIn)
        assertEquals(50000L, lines[1].paise)
    }

    @Test fun filesThatCantBeRead() {
        assertEquals(StatementRead.Unreadable, StatementFile.read("Name,Phone\nA,123\n".toByteArray()))
        assertEquals(StatementRead.Unreadable, StatementFile.read("not json [".toByteArray()))
        assertTrue(StatementFile.read("%PDF-1.4".toByteArray()) is StatementRead.Unsupported)
        // A broken old Excel file.
        assertEquals(StatementRead.Unreadable, StatementFile.read(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte())))
    }

    private val incomeCats = setOf("salary", "gifts")
    private fun memoryFor(t: StatementTable) = StatementMemory(
        layout = StatementColumns.guess(t),
        banks = mapOf("banka" to "acc-a", "bankb" to "acc-b"),
        categories = mapOf(
            "foodanddining" to StatementChoice.Category("food"),
            "travel" to StatementChoice.Category("travel"),
            "receivedfrompeople" to StatementChoice.Category("gifts"),
            "ownaccounttransfer" to StatementChoice.TransferTo("acc-b"),
        ),
    )

    @Test fun choicesMakeTheRightEntries() {
        val t = read(ownJson)
        val rows = StatementRows.resolve(StatementRows.lines(t, StatementColumns.guess(t)), memoryFor(t)) { it in incomeCats }
        assertTrue(rows.all { it.ready })
        val forms = rows.map { StatementRows.form(it)!! }
        assertEquals(EntryType.EXPENSE, forms[0].type)
        assertEquals("180", forms[0].amountText)
        assertEquals("acc-a", forms[0].accountId)
        assertEquals("TEA SHOP · lunc", forms[0].note)
        assertEquals(EntryType.INCOME, forms[2].type)
        assertEquals("gifts", forms[2].categoryId)
        assertEquals(EntryType.TRANSFER, forms[3].type)
        assertEquals("acc-a", forms[3].accountId); assertEquals("acc-b", forms[3].toAccountId)
        // Skip hides; a category of the wrong kind asks again.
        val skip = memoryFor(t).let { it.copy(categories = it.categories + ("travel" to StatementChoice.Skip) + ("foodanddining" to StatementChoice.Category("salary"))) }
        val again = StatementRows.resolve(StatementRows.lines(t, StatementColumns.guess(t)), skip) { it in incomeCats }
        assertTrue(again[1].skipped)
        assertNull(again[0].choice)
        assertFalse(again[0].ready)
    }

    @Test fun alreadyInTheApp() {
        val t = read("Date,Narration,Debit,Credit\n03/12/2026,CHAI ONE,60,\n03/12/2026,CHAI TWO,60,\n04/12/2026,SHOP,90,\n05/12/2026,TRASHED,10,\n")
        val memory = StatementMemory(StatementColumns.guess(t), oneAccount = "acc-a", categories = emptyMap())
        val rows = StatementRows.resolve(StatementRows.lines(t, memory.layout), memory) { false }
        val existing = listOf(
            StatementExisting("e1", LocalDate.of(2026, 12, 3), 6000, "acc-a", moneyIn = false, note = "chai two"),
            StatementExisting("e2", LocalDate.of(2026, 12, 4), 9000, "acc-a", moneyIn = true, note = ""), // other direction
            // An entry in Trash is never passed in.
        )
        val marked = StatementRows.markAlready(rows, existing)
        // Two equal rows against one entry: the one whose note matches is taken, the other stays ticked.
        assertEquals(listOf(false, true, false, false), marked.map { it.already })
        // The same file twice: every row is already there.
        val all = rows.map { StatementExisting("x${it.line.index}", it.line.date, it.line.paise!!, "acc-a", false, it.line.description) }
        assertTrue(StatementRows.markAlready(rows, all).all { it.already })
    }

    @Test fun rememberedChoicesComeBack() {
        val t = read(ownJson)
        val m = memoryFor(t).copy(categories = memoryFor(t).categories + ("x" to StatementChoice.Skip) + ("y" to StatementChoice.Category("a", "b")))
        val key = StatementRows.memoryKey(t.header)
        val back = StatementRows.decode(StatementRows.encode(mapOf(key to m)))
        assertEquals(m, back[key])
        assertEquals(emptyMap<String, StatementMemory>(), StatementRows.decode("rubbish"))
    }

    @Test fun categoryNamesLikeTheUsersAreMatched() {
        val m = StatementRows.autoMatch(listOf("Food and Dining", "Odd one"), listOf("food" to "Food and dining", "x" to "Shopping"))
        assertEquals(mapOf("foodanddining" to StatementChoice.Category("food")), m)
    }

    @Test fun csvQuotesAndSeparators() {
        val g = StatementFile.csv("a;b;c\n\"x;1\";\"say \"\"hi\"\"\";3\r\n")
        assertEquals(listOf(listOf("a", "b", "c"), listOf("x;1", "say \"hi\"", "3")), g)
    }

    @Test fun layoutNeedsDateAndAmounts() {
        assertFalse(StatementLayout(date = "d").complete)
        assertTrue(StatementLayout(date = "d", amount = "a").complete)
        assertFalse(StatementLayout(date = "d", way = AmountWay.DEBIT_CREDIT, debit = "x").complete)
    }
}
