package com.darsh.expensetracker.feature.planning.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.ReportCategoryRow
import com.darsh.expensetracker.feature.planning.data.BudgetMonth
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.Budgets
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** The budget being added or changed. [categoryId] null with [isNew] false is the overall budget. */
data class BudgetForm(val isNew: Boolean, val categoryId: String?, val amountText: String, val error: String? = null)

/** The Plan tab (v0.6): budgets first (spec 6.1). */
@HiltViewModel
class PlanViewModel @Inject constructor(private val budgets: BudgetRepository) : ViewModel() {
    private val month: YearMonth = YearMonth.now()

    val budgetMonth: StateFlow<BudgetMonth?> =
        budgets.observeMonth(month).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Changes when this month's spending does, so the app can check budget alerts right after a save. */
    val spendingSignal: Flow<Long> = budgets.observeSpendingSignal(month)

    private val _form = MutableStateFlow<BudgetForm?>(null)
    val form: StateFlow<BudgetForm?> = _form.asStateFlow()

    fun today(): LocalDate = LocalDate.now()

    /** Top-level spending categories that don't have a budget yet. */
    fun freeCategories(view: BudgetMonth): List<ReportCategoryRow> {
        val used = view.statuses.map { it.categoryId }.toSet()
        return view.categories.filter { it.kind == "EXPENSE" && it.parentId == null && !it.isDeleted && it.id !in used }
            .sortedBy { it.name }
    }

    fun startNew(categoryId: String?) { _form.value = BudgetForm(isNew = true, categoryId = categoryId, amountText = "") }

    fun startEdit(categoryId: String?, limitPaise: Long) {
        _form.value = BudgetForm(isNew = false, categoryId = categoryId, amountText = (limitPaise / 100).toString() + if (limitPaise % 100 != 0L) "." + (limitPaise % 100).toString().padStart(2, '0') else "")
    }

    fun pickCategory(categoryId: String?) { _form.value = _form.value?.copy(categoryId = categoryId, error = null) }
    fun setAmount(text: String) { _form.value = _form.value?.copy(amountText = text, error = null) }
    fun dismiss() { _form.value = null }

    fun save() {
        val f = _form.value ?: return
        val paise = Budgets.parseLimit(f.amountText)
        if (paise == null) { _form.value = f.copy(error = "Enter a monthly limit above ₹0"); return }
        viewModelScope.launch {
            budgets.save(f.categoryId, paise, month)
            _form.value = null
        }
    }

    fun delete() {
        val f = _form.value ?: return
        viewModelScope.launch {
            budgets.delete(f.categoryId)
            _form.value = null
        }
    }
}
