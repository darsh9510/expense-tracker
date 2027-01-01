package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.AccountMoney
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.transactions.data.AccountEntry
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject

/** One account's page (spec 13.1): its balance, balance line and one month of its entries. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AccountPageViewModel @Inject constructor(
    private val entries: EntryRepository,
    accounts: AccountDao,
) : ViewModel() {

    private val _accountId = MutableStateFlow<String?>(null)
    private val _month = MutableStateFlow(com.darsh.expensetracker.core.common.PayMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    /** Opens the page for [accountId], starting on this month when it's a different account. */
    fun start(accountId: String) {
        if (_accountId.value != accountId) _month.value = com.darsh.expensetracker.core.common.PayMonth.now()
        _accountId.value = accountId
    }

    fun setMonth(month: YearMonth) { _month.value = month }

    /** The last month that can be opened: this month, or the furthest one with a planned entry (spec 21.1). */
    val lastMonth: StateFlow<YearMonth> = entries.observeLastMonth()
        .onEach { last -> if (_month.value > last) _month.value = com.darsh.expensetracker.core.common.PayMonth.now() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), com.darsh.expensetracker.core.common.PayMonth.now())

    /** The account with its live balance, archived ones too. Null while loading or once it's gone. */
    val account: StateFlow<AccountWithBalance?> = combine(accounts.observeWithBalances(), _accountId) { list, id -> list.firstOrNull { it.id == id } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val opening = account.filterNotNull().map { it.id to it.openingDate }.distinctUntilChanged()

    /** The month's entries on the account, each with what it did to the balance. Null while loading. */
    val monthEntries: StateFlow<List<AccountEntry>?> = combine(opening, _month) { o, m -> Triple(o.first, o.second, m) }
        .flatMapLatest { (id, openingDate, m) -> entries.observeAccountMonth(id, openingDate, m) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The balance at the end of each of the last 12 months, oldest first, ending with today's balance. */
    val balanceLine: StateFlow<List<Pair<YearMonth, Long>>> = _accountId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else combine(entries.observeAccountMonthChanges(id), account.filterNotNull()) { changes, a ->
            val months = AccountMoney.lastMonths(com.darsh.expensetracker.core.common.PayMonth.now())
            months.zip(AccountMoney.closingBalances(a.balancePaise, changes, months))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
