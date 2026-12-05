package com.darsh.expensetracker.feature.transactions

import com.darsh.expensetracker.feature.transactions.domain.Income
import com.darsh.expensetracker.feature.transactions.domain.IncomeEntry
import com.darsh.expensetracker.feature.transactions.domain.SalaryForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Spec 4.7 checks that don't need a phone. */
class IncomeRulesTest {
    private val dec = YearMonth.of(2026, 12)
    private val entries = listOf(
        IncomeEntry("2026-12-01", 50_000_00, Income.SALARY_CATEGORY),
        IncomeEntry("2026-11-01", 50_000_00, Income.SALARY_CATEGORY),
        IncomeEntry("2025-12-01", 45_000_00, Income.SALARY_CATEGORY),
        IncomeEntry("2026-12-15", 700_00, "cat_other_income"),
    )

    @Test fun salaryIsAddedUpForTheMonthAndYear() {
        val salary = Income.line(entries, Income.SALARY_CATEGORY, dec)
        assertEquals(50_000_00L, salary.monthPaise)
        assertEquals(100_000_00L, salary.yearPaise)
        assertEquals(listOf("2026-12-01", "2026-11-01", "2025-12-01"), salary.latest.map { it.date })
    }

    @Test fun noSalaryThisMonthIsZero() =
        assertEquals(0L, Income.line(entries, Income.SALARY_CATEGORY, YearMonth.of(2027, 1)).monthPaise)

    private fun form(amount: String = "50000", payday: String = "1", month: YearMonth = YearMonth.of(2027, 1)) =
        SalaryForm(amountText = amount, paydayText = payday, accountId = "hdfc", fromMonth = month)

    @Test fun salaryFormIsChecked() {
        val ok = Income.check(form(), LocalDate.of(2026, 12, 5)) as Income.SalaryCheck.Valid
        assertEquals(50_000_00L, ok.amountPaise)
        assertEquals(LocalDate.of(2027, 1, 1), ok.start)
        assertTrue(Income.check(form(amount = ""), LocalDate.of(2026, 12, 5)) is Income.SalaryCheck.Invalid)
        assertTrue(Income.check(form(payday = "32"), LocalDate.of(2026, 12, 5)) is Income.SalaryCheck.Invalid)
        assertTrue(Income.check(form().copy(accountId = null), LocalDate.of(2026, 12, 5)) is Income.SalaryCheck.Invalid)
    }

    @Test fun aPaydayThatHasPassedCantBeTheStart() =
        assertTrue(Income.check(form(month = dec), LocalDate.of(2026, 12, 5)) is Income.SalaryCheck.Invalid)

    @Test fun payday31InFebruaryIsTheLastDay() {
        val ok = Income.check(form(payday = "31", month = YearMonth.of(2027, 2)), LocalDate.of(2026, 12, 5)) as Income.SalaryCheck.Valid
        assertEquals(LocalDate.of(2027, 2, 28), ok.start)
    }

    @Test fun firstOpenMonth() {
        assertEquals(dec, Income.firstOpenMonth(25, LocalDate.of(2026, 12, 5)))
        assertEquals(YearMonth.of(2027, 1), Income.firstOpenMonth(1, LocalDate.of(2026, 12, 5)))
    }
}
