package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.IncomeSourceEntity
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.IncomeRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryPrefill
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Income
import com.darsh.expensetracker.feature.transactions.domain.IncomeLine
import com.darsh.expensetracker.feature.transactions.domain.RecurringRule
import com.darsh.expensetracker.feature.transactions.domain.SalaryForm
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** The Income screen (specs 4.7 and 4.8). */
@HiltViewModel
class IncomeViewModel @Inject constructor(
    private val income: IncomeRepository,
    entries: EntryRepository,
) : ViewModel() {

    init { viewModelScope.launch { income.ensureAllowance() } }

    data class State(
        val salary: IncomeSourceEntity?,
        val salaryRule: RecurringRule?,
        val salaryLine: IncomeLine,
        val allowance: IncomeSourceEntity?,
        val allowanceLine: IncomeLine,
        /** Recurring income rules that aren't the salary. */
        val otherRules: List<RecurringRule>,
    )

    val state: StateFlow<State?> = combine(income.observeSources(), income.observeEntries(), income.observeOtherRules()) { sources, list, rules ->
        val month = YearMonth.now()
        val salary = sources.firstOrNull { it.kind == IncomeRepository.FIXED && it.categoryId == Income.SALARY_CATEGORY }
        State(
            salary = salary,
            salaryRule = rules.firstOrNull { it.id == salary?.recurringRuleId },
            salaryLine = Income.line(list, Income.SALARY_CATEGORY, month),
            allowance = sources.firstOrNull { it.kind == IncomeRepository.VARIABLE && it.categoryId == Income.ALLOWANCE_CATEGORY },
            allowanceLine = Income.line(list, Income.ALLOWANCE_CATEGORY, month),
            otherRules = rules.filter { it.id != salary?.recurringRuleId },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val accounts: StateFlow<List<AccountWithBalance>> =
        entries.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _reminderDay = MutableStateFlow<Int?>(null)
    val reminderDay: StateFlow<Int?> = _reminderDay.asStateFlow()

    init { viewModelScope.launch { _reminderDay.value = income.allowanceReminderDay() } }

    fun setReminderDay(day: Int?) {
        _reminderDay.value = day
        viewModelScope.launch { income.setAllowanceReminderDay(day) }
    }

    // ----- The salary screen -----

    private val _form = MutableStateFlow(SalaryForm(fromMonth = YearMonth.now()))
    val form: StateFlow<SalaryForm> = _form.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun startSalary() {
        _message.value = null
        viewModelScope.launch {
            val today = LocalDate.now()
            val s = income.salary()
            val r = s?.recurringRuleId?.let { income.rule(it) }
            val payday = r?.dayOfMonth ?: 1
            _form.value = SalaryForm(
                name = s?.name ?: "Salary",
                amountText = (r?.draft?.amountPaise ?: s?.expectedAmountPaise)?.let { EntryForm.amountText(it) }.orEmpty(),
                paydayText = payday.toString(),
                accountId = r?.draft?.accountId ?: s?.accountId ?: accounts.value.firstOrNull()?.id,
                fromMonth = Income.firstOpenMonth(payday, today),
            )
        }
    }

    fun update(change: (SalaryForm) -> SalaryForm) {
        _form.value = change(_form.value)
        _message.value = null
    }

    fun saveSalary(onSaved: () -> Unit) {
        when (val c = Income.check(_form.value, LocalDate.now())) {
            is Income.SalaryCheck.Invalid -> _message.value = c.message
            is Income.SalaryCheck.Valid -> viewModelScope.launch {
                val error = income.saveSalary(c)
                if (error == null) onSaved() else _message.value = error
            }
        }
    }

    fun stopSalary(lastDay: LocalDate, onDone: () -> Unit) = viewModelScope.launch { income.stopSalary(lastDay); onDone() }

    fun makeSalary(ruleId: String) = viewModelScope.launch { income.makeSalary(ruleId) }

    /** "Log allowance": a new income entry set to the Allowance category and its usual account (spec 4.8). */
    fun allowancePrefill(): EntryPrefill = EntryPrefill(
        type = EntryType.INCOME, amountPaise = 0, accountId = state.value?.allowance?.accountId,
        categoryId = Income.ALLOWANCE_CATEGORY, subcategoryId = null, note = "", date = LocalDate.now().toString(),
    )
}
