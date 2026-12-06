package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.common.StartupTimes
import kotlinx.coroutines.flow.onEach
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject

/** The Transactions tab and Home (spec 2.13). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ListViewModel @Inject constructor(
    entries: EntryRepository,
    cards: com.darsh.expensetracker.core.database.CreditCardStore,
) : ViewModel() {

    private val _month = MutableStateFlow(YearMonth.now())
    /** The month the Transactions tab shows. */
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    val monthEntries: StateFlow<List<EntryRow>?> = _month.flatMapLatest { entries.observeMonth(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Refunds of the shown month's expenses, whenever they arrived (spec 2.6). */
    val monthRefunds: StateFlow<List<EntryRow>> = _month.flatMapLatest { entries.observeRefundsOfMonth(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val thisMonthRefunds: StateFlow<List<EntryRow>> = entries.observeRefundsOfMonth(YearMonth.now())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Home always shows the current month. */
    val thisMonth: StateFlow<List<EntryRow>> = entries.observeMonth(YearMonth.now()).onEach { StartupTimes.mark("Home: this month's entries") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recent: StateFlow<List<EntryRow>> = entries.observeRecent(5).onEach { StartupTimes.mark("Home: recent entries") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val accounts: StateFlow<List<AccountWithBalance>> = entries.observeAccounts().onEach { StartupTimes.mark("Home: account balances") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Each card's bill line for Home, by account id (spec 4.2). */
    val cardLines: StateFlow<Map<String, String>> = cards.observe().onEach { StartupTimes.mark("Home: card bills") }
        .map { views -> views.mapValues { (_, v) -> com.darsh.expensetracker.core.common.CardCycle.billedText(v.status) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun previousMonth() { _month.value = _month.value.minusMonths(1) }
    fun nextMonth() { _month.value = _month.value.plusMonths(1) }
    fun setMonth(month: YearMonth) { _month.value = month }
}
