package com.darsh.expensetracker.feature.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.IncomeRepository
import com.darsh.expensetracker.feature.transactions.data.RecurringRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.Income
import com.darsh.expensetracker.feature.transactions.domain.SalaryForm
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.YearMonth

/** Spec 4.7 and 4.8 checks with a real database. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class IncomeRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var entries: EntryRepository
    private lateinit var recurring: RecurringRepository
    private lateinit var income: IncomeRepository

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        val settings = SettingsStore(db.settingsDao())
        entries = EntryRepository(db.transactionDao(), TagRepository(db.tagDao()), settings, db.accountDao(), db.historyDao(), SplitRepository(db.splitDao(), LedgerRepository(db.ledgerDao())))
        val categories = CategoryRepository(db.categoryDao())
        categories.ensureStarterSet()
        recurring = RecurringRepository(db.recurringDao(), entries, categories)
        income = IncomeRepository(db.incomeSourceDao(), recurring, settings)
        db.accountDao().upsert(
            AccountEntity(
                id = "hdfc", createdAt = 1, updatedAt = 1, name = "HDFC", type = "BANK", icon = "Bank", color = "#2E7D32",
                openingBalancePaise = 0, openingDate = "2026-01-01", includeInNetWorth = true, isArchived = false, sortOrder = 0,
            ),
        )
    }

    @After fun close() = db.close()

    private suspend fun setSalary(amount: String, from: YearMonth, today: LocalDate, payday: String = "1") {
        val v = Income.check(SalaryForm(amountText = amount, paydayText = payday, accountId = "hdfc", fromMonth = from), today) as Income.SalaryCheck.Valid
        assertNull(income.saveSalary(v, today))
    }

    private suspend fun runDays(from: LocalDate, to: LocalDate) {
        var d = from
        while (d <= to) { recurring.runDue(d); d = d.plusDays(1) }
    }

    private suspend fun salaries(): List<Pair<String, Long>> = (1..3).flatMap { m ->
        entries.observeMonth(YearMonth.of(2027, m)).first().filter { it.categoryId == Income.SALARY_CATEGORY }.map { it.date to it.amountPaise }
    }.sortedBy { it.first }

    @Test fun salaryIsAddedOnPaydayToItsAccount() = runTest {
        setSalary("50000", YearMonth.of(2027, 1), LocalDate.of(2026, 12, 5))
        runDays(LocalDate.of(2026, 12, 5), LocalDate.of(2027, 1, 1))
        assertEquals(listOf("2027-01-01" to 50_000_00L), salaries())
        val e = entries.observeMonth(YearMonth.of(2027, 1)).first().single()
        assertEquals("INCOME", e.type)
        assertEquals("HDFC", e.accountName)
    }

    @Test fun aRaiseFromFebruaryKeepsJanuary() = runTest {
        setSalary("50000", YearMonth.of(2027, 1), LocalDate.of(2026, 12, 5))
        runDays(LocalDate.of(2026, 12, 5), LocalDate.of(2027, 1, 10))
        setSalary("55000", YearMonth.of(2027, 2), LocalDate.of(2027, 1, 10))
        runDays(LocalDate.of(2027, 1, 11), LocalDate.of(2027, 3, 2))
        assertEquals(listOf("2027-01-01" to 50_000_00L, "2027-02-01" to 55_000_00L, "2027-03-01" to 55_000_00L), salaries())
        assertEquals(55_000_00L, income.salary()!!.expectedAmountPaise)
    }

    @Test fun changingBeforeItStartsEditsTheSameRule() = runTest {
        setSalary("50000", YearMonth.of(2027, 1), LocalDate.of(2026, 12, 5))
        val first = income.salary()!!.recurringRuleId
        setSalary("52000", YearMonth.of(2027, 1), LocalDate.of(2026, 12, 6))
        assertEquals(first, income.salary()!!.recurringRuleId)
        runDays(LocalDate.of(2026, 12, 6), LocalDate.of(2027, 1, 1))
        assertEquals(listOf("2027-01-01" to 52_000_00L), salaries())
    }

    @Test fun payday31InFebruary() = runTest {
        setSalary("50000", YearMonth.of(2027, 1), LocalDate.of(2026, 12, 5), payday = "31")
        runDays(LocalDate.of(2026, 12, 5), LocalDate.of(2027, 3, 1))
        assertEquals(listOf("2027-01-31", "2027-02-28"), salaries().map { it.first })
    }

    @Test fun stoppedSalaryAddsNoMore() = runTest {
        setSalary("50000", YearMonth.of(2027, 1), LocalDate.of(2026, 12, 5))
        runDays(LocalDate.of(2026, 12, 5), LocalDate.of(2027, 1, 15))
        income.stopSalary(LocalDate.of(2027, 1, 15), today = LocalDate.of(2027, 1, 15))
        runDays(LocalDate.of(2027, 1, 16), LocalDate.of(2027, 3, 2))
        assertEquals(listOf("2027-01-01" to 50_000_00L), salaries())
    }

    @Test fun allowanceIsThereFromTheStartAndLoggedPerMonth() = runTest {
        income.ensureAllowance()
        income.ensureAllowance()
        assertEquals(1, db.incomeSourceDao().all().count { it.categoryId == Income.ALLOWANCE_CATEGORY })
        assertFalse(income.allowanceLoggedIn(YearMonth.of(2026, 12)))
        db.transactionDao().upsert(
            com.darsh.expensetracker.core.database.entity.TransactionEntity(
                id = "a1", createdAt = 1, updatedAt = 1, type = "INCOME", amountPaise = 5_000_00, mySharePaise = 5_000_00,
                date = "2026-12-03", time = null, accountId = "hdfc", toAccountId = null, categoryId = Income.ALLOWANCE_CATEGORY,
                subcategoryId = null, note = null, direction = null, personId = null, paidByPersonId = null, refundOfId = null,
                recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
            ),
        )
        assertTrue(income.allowanceLoggedIn(YearMonth.of(2026, 12)))
        assertEquals(5_000_00L, Income.line(income.observeEntries().first(), Income.ALLOWANCE_CATEGORY, YearMonth.of(2026, 12)).monthPaise)
    }

    @Test fun aRuleMadeByHandCanBecomeTheSalary() = runTest {
        recurring.save(
            com.darsh.expensetracker.feature.transactions.domain.RecurringRule(
                "", "Pay", com.darsh.expensetracker.feature.transactions.domain.EntryDraft(
                    com.darsh.expensetracker.feature.transactions.domain.EntryType.INCOME, 40_000_00, Income.SALARY_CATEGORY, null, "hdfc", null, null, emptyList(),
                ),
                com.darsh.expensetracker.feature.transactions.domain.Frequency.MONTHLY, 1, emptySet(), 1, "2027-01-01", null, "2027-01-01",
                com.darsh.expensetracker.feature.transactions.domain.RecurringMode.AUTO, false,
            ),
            today = LocalDate.of(2026, 12, 5),
        ).getOrThrow()
        val ruleId = income.observeOtherRules().first().single().id
        income.makeSalary(ruleId)
        assertEquals(ruleId, income.salary()!!.recurringRuleId)
        assertEquals(40_000_00L, income.salary()!!.expectedAmountPaise)
    }
}
