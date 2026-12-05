package com.darsh.expensetracker.feature.reports

import com.darsh.expensetracker.feature.reports.domain.CsvExport
import com.darsh.expensetracker.feature.reports.domain.CsvRow
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

/** Spec 5.9 checks for the CSV. */
class CsvExportTest {
    private fun row(date: String, note: String = "", paise: Long = 1_234_50) =
        CsvRow(date, "EXPENSE", paise, paise, "HDFC", "", "Food", "Groceries", listOf("#goa"), listOf("Rahul"), note)

    @Test fun amountsArePlainNumbers() {
        assertEquals("1234.50", CsvExport.amount(1_234_50))
        assertEquals("0.05", CsvExport.amount(5))
        assertEquals("-12.00", CsvExport.amount(-12_00))
    }

    @Test fun commasAndQuotesStayInOneColumn() {
        val csv = CsvExport.build(listOf(row("2026-12-01", note = "Dinner, \"Taj\"\nwith team")))
        val second = csv.split("\r\n")[1]
        assertEquals("2026-12-01,Expense,1234.50,1234.50,HDFC,,Food,Groceries,#goa,Rahul,\"Dinner, \"\"Taj\"\"\nwith team\"", second)
    }

    @Test fun headerThenOldestFirst() {
        val lines = CsvExport.build(listOf(row("2026-12-05"), row("2026-12-01"))).split("\r\n")
        assertEquals("Date,Type,Amount,Your share,Account,To account,Category,Subcategory,Tags,Person,Note", lines[0])
        assertEquals(listOf("2026-12-01", "2026-12-05"), lines.drop(1).filter { it.isNotEmpty() }.map { it.substringBefore(',') })
    }

    @Test fun fileNames() {
        assertEquals("expenses_2026-12.csv", CsvExport.fileName("expenses", Period.of(PeriodKind.MONTH, LocalDate.of(2026, 12, 5)), "csv"))
        assertEquals("report_2026.pdf", CsvExport.fileName("report", Period.of(PeriodKind.YEAR, LocalDate.of(2026, 12, 5)), "pdf"))
    }
}
