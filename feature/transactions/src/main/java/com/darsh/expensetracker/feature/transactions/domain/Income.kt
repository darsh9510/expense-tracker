package com.darsh.expensetracker.feature.transactions.domain

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.PlannedReminder
import com.darsh.expensetracker.core.common.ReminderChannel
import com.darsh.expensetracker.core.common.Reminders
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** One income entry, for the Income screen's totals (specs 4.7 and 4.8). */
data class IncomeEntry(val date: String, val amountPaise: Long, val categoryId: String?)

/** A line on the Income screen: this month's and this year's total, and the latest amounts. */
data class IncomeLine(val monthPaise: Long, val yearPaise: Long, val latest: List<IncomeEntry>)

/** What was typed on the salary screen (spec 4.7). [fromMonth] is the first month the salary (or the change) applies to. */
data class SalaryForm(
    val name: String = "Salary",
    val amountText: String = "",
    val paydayText: String = "1",
    val accountId: String? = null,
    val fromMonth: YearMonth,
)

/** The income rules of specs 4.7 and 4.8. Pure, so tested without a phone. */
object Income {
    const val SALARY_CATEGORY = StarterCategories.SALARY_ID
    const val ALLOWANCE_CATEGORY = StarterCategories.ALLOWANCE_ID
    const val ALLOWANCE_KIND = "ALLOWANCE_LOG"

    /** Totals for one category: entries in [month], in its year, and the latest three, newest first. */
    fun line(entries: List<IncomeEntry>, categoryId: String, month: YearMonth): IncomeLine {
        val mine = entries.filter { it.categoryId == categoryId }
        val inMonth = mine.filter { YearMonth.from(LocalDate.parse(it.date)) == month }
        val inYear = mine.filter { LocalDate.parse(it.date).year == month.year }
        return IncomeLine(inMonth.sumOf { it.amountPaise }, inYear.sumOf { it.amountPaise }, mine.sortedByDescending { it.date }.take(3))
    }

    sealed interface SalaryCheck {
        data class Valid(val name: String, val amountPaise: Long, val payday: Int, val accountId: String, val start: LocalDate) : SalaryCheck
        data class Invalid(val message: String) : SalaryCheck
    }

    /**
     * Checks the salary form. The first payday it applies to must not have passed: entries already added
     * stay as they are, so a change starts from a payday still to come.
     */
    fun check(f: SalaryForm, today: LocalDate): SalaryCheck {
        val name = f.name.trim().ifEmpty { return SalaryCheck.Invalid("Give it a name, like Salary.") }
        val amount = Money.parse(f.amountText)?.takeIf { it > 0 } ?: return SalaryCheck.Invalid("Enter the salary, more than ₹0.")
        val payday = f.paydayText.trim().toIntOrNull()?.takeIf { it in 1..31 } ?: return SalaryCheck.Invalid("Payday is a day from 1 to 31.")
        val account = f.accountId ?: return SalaryCheck.Invalid("Pick the account it arrives in.")
        val start = Recurring.dayIn(f.fromMonth, payday)
        if (start < today) return SalaryCheck.Invalid("That payday has passed. Pick a month whose payday is still to come.")
        return SalaryCheck.Valid(name, amount, payday, account, start)
    }

    /** The first month whose payday hasn't passed: this month, or next month after payday. */
    fun firstOpenMonth(payday: Int, today: LocalDate): YearMonth {
        val thisMonth = YearMonth.from(today)
        return if (Recurring.dayIn(thisMonth, payday) >= today) thisMonth else thisMonth.plusMonths(1)
    }

    /** The day before the new salary starts: where the old rule ends. */
    fun oldRuleEnds(newStart: LocalDate): LocalDate = newStart.minusDays(1)

    /**
     * The "log your allowance" reminder (spec 4.8): on [day] each month, skipped once an allowance entry
     * is logged that month. [day] null means off.
     */
    fun allowanceReminder(day: Int?, loggedThisMonth: Boolean, today: LocalDate, zone: ZoneId): PlannedReminder? {
        if (day == null || loggedThisMonth) return null
        val date = Recurring.dayIn(YearMonth.from(today), day)
        return PlannedReminder(
            ALLOWANCE_KIND, "allowance", Reminders.fireAt(date, zone),
            Notice(ReminderChannel.INCOME, "Allowance", "Has your allowance come this month? Tap to log it.", "income_allowance"),
        )
    }
}
