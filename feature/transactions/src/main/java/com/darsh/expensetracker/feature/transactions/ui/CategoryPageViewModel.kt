package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.CategoryDao
import com.darsh.expensetracker.core.database.entity.CategoryEntity
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryPage
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

/** One category's page (spec 13.3): the month on screen and the five months before it. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CategoryPageViewModel @Inject constructor(
    private val entries: EntryRepository,
    private val categories: CategoryDao,
) : ViewModel() {

    private val _categoryId = MutableStateFlow<String?>(null)
    private val _category = MutableStateFlow<CategoryEntity?>(null)
    val category: StateFlow<CategoryEntity?> = _category.asStateFlow()
    private val _month = MutableStateFlow(com.darsh.expensetracker.core.common.PayMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()
    /** A subcategory name to show only, or null for the whole category. */
    private val _sub = MutableStateFlow<String?>(null)
    val sub: StateFlow<String?> = _sub.asStateFlow()

    fun start(categoryId: String) {
        if (_categoryId.value == categoryId) return
        _categoryId.value = categoryId
        _month.value = com.darsh.expensetracker.core.common.PayMonth.now()
        _sub.value = null
        _category.value = null
        viewModelScope.launch { _category.value = categories.get(categoryId) }
    }

    fun setMonth(m: YearMonth) { _month.value = m }
    fun setSub(name: String?) { _sub.value = name }

    /** The last month that can be opened: this month, or the furthest one with a planned entry (spec 21.1). */
    val lastMonth: StateFlow<YearMonth> = entries.observeLastMonth()
        .onEach { last -> if (_month.value > last) _month.value = com.darsh.expensetracker.core.common.PayMonth.now() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.darsh.expensetracker.core.common.PayMonth.now())

    /** Everything the page shows for the month on screen. */
    data class View(
        val month: YearMonth,
        val totalPaise: Long,
        val lastPaise: Long,
        val usual: CategoryPage.Usual?,
        /** The 6 months ending with the month on screen, oldest first. */
        val bars: List<Pair<YearMonth, Long>>,
        /** Subcategory lines for the month (whole category only), as on the Where it went page. */
        val parts: List<com.darsh.expensetracker.feature.transactions.domain.CategoryPart>,
        val entries: List<EntryRow>,
        val hasAny: Boolean,
    )

    val view: StateFlow<View?> = combine(_categoryId, _month, _category, com.darsh.expensetracker.core.common.PayMonth.day) { id, m, c, _ -> Triple(id, m, c) }
        .flatMapLatest { (id, m, c) ->
            if (id == null || c == null) return@flatMapLatest flowOf(null)
            // Months may start on payday (spec 18.1).
            val from = com.darsh.expensetracker.core.common.PayMonth.start(m.minusMonths(5)).toString()
            val to = com.darsh.expensetracker.core.common.PayMonth.end(m).toString()
            val income = c.kind == "INCOME"
            combine(entries.observeBetween(from, to), entries.observeRefundsOfExpensesBetween(from, to), _sub) { list, refunds, sub ->
                val totals = CategoryPage.monthTotals(list, refunds, id, income, sub)
                val first = list.minOfOrNull { it.date }?.let { com.darsh.expensetracker.core.common.PayMonth.of(java.time.LocalDate.parse(it)) }
                // Older history than the window means every month before counts.
                val firstMonth = if (first != null && first <= m.minusMonths(5)) YearMonth.of(1970, 1) else first
                val monthRows = list.filter { com.darsh.expensetracker.core.common.PayMonth.of(java.time.LocalDate.parse(it.date)) == m }
                val monthRefunds = refunds.filter { r -> monthRows.any { it.id == r.refundOfId } }
                View(
                    month = m,
                    totalPaise = totals[m] ?: 0,
                    lastPaise = totals[m.minusMonths(1)] ?: 0,
                    usual = CategoryPage.usual(totals, m, firstMonth),
                    bars = (5 downTo 0).map { m.minusMonths(it.toLong()) }.map { it to (totals[it] ?: 0) },
                    parts = if (income || sub != null) emptyList() else EntryList.categoryParts(monthRows, monthRefunds, id),
                    entries = CategoryPage.entries(monthRows, id, income, sub),
                    hasAny = totals.values.any { it != 0L },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
