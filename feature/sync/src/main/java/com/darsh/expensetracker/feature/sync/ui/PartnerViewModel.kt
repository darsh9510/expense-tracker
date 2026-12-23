package com.darsh.expensetracker.feature.sync.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.PartnerRepository
import com.darsh.expensetracker.feature.sync.data.PartnerResult
import com.darsh.expensetracker.feature.sync.data.PartnerView
import com.darsh.expensetracker.feature.sync.domain.AccountState
import com.darsh.expensetracker.feature.sync.domain.PartnerCode
import com.darsh.expensetracker.feature.sync.domain.PartnerLink
import com.darsh.expensetracker.feature.sync.domain.PartnerShares
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Something you can tick in "What Priya can see" (spec 19.2): an account, or a budget by its category ("all" for the overall one). */
data class ShareChoice(val id: String, val name: String)

/** Settings › Partner (specs 19.1, 19.2) and your partner's page (spec 19.3). */
@HiltViewModel
class PartnerViewModel @Inject constructor(
    private val partner: PartnerRepository,
    auth: AuthRepository,
    db: AppDatabase,
) : ViewModel() {
    val account: StateFlow<AccountState?> = auth.observeState().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val link: StateFlow<PartnerLink?> = partner.observeLink().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val invite: StateFlow<Pair<String, Long>?> = partner.observeInvite().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val shares: StateFlow<PartnerShares> = partner.observeShares().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PartnerShares())
    val myName: StateFlow<String> = partner.observeMyName().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** Your accounts and budgets, to tick (spec 19.2). Archived accounts can't be shared. */
    val choices: StateFlow<Pair<List<ShareChoice>, List<ShareChoice>>> = combine(
        db.accountDao().observeWithBalances(), db.planningDao().observeBudgets(), db.categoryDao().observeAll(),
    ) { accounts, budgets, categories ->
        val a = accounts.filter { !it.isArchived }.sortedBy { it.sortOrder }.map { ShareChoice(it.id, it.name) }
        val b = budgets.map { it.categoryId }.distinct().map { id ->
            ShareChoice(id ?: ALL, if (id == null) ALL_NAME else categories.firstOrNull { it.id == id }?.name ?: "Budget")
        }.sortedWith(compareBy({ it.id != ALL }, { it.name }))
        a to b
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList<ShareChoice>() to emptyList())

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    /** A line on the screen, never a pop-up. */
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _view = MutableStateFlow<PartnerView?>(null)
    val view: StateFlow<PartnerView?> = _view.asStateFlow()

    /** Checks the link with the cloud when Settings › Partner opens. */
    fun refresh() = viewModelScope.launch {
        if (account.value !is AccountState.SignedIn && account.first { it != null } !is AccountState.SignedIn) return@launch
        (partner.refresh() as? PartnerResult.Refused)?.let { _message.value = it.message }
    }

    fun invite() = act { partner.invite().also { if (it is PartnerResult.Done) _message.value = null } }

    fun link(typed: String) {
        val code = PartnerCode.clean(typed)
        if (!PartnerCode.looksRight(code)) { _message.value = "Codes are 6 letters and numbers, like KTRM4P."; return }
        act { partner.link(code).also { r -> if (r is PartnerResult.Done) _message.value = "Linked with ${r.value}." } }
    }

    fun stop() = act { partner.stop().also { if (it is PartnerResult.Done) { _message.value = "Sharing stopped."; _view.value = null } } }

    fun setAccount(id: String, on: Boolean) = viewModelScope.launch { partner.setShares(shares.value.withAccount(id, on)) }
    fun setBudget(id: String, on: Boolean) = viewModelScope.launch { partner.setShares(shares.value.withBudget(id, on)) }
    fun setNotes(on: Boolean) = viewModelScope.launch { partner.setShares(shares.value.copy(notes = on)) }
    fun setMyName(name: String) = viewModelScope.launch { partner.setMyName(name) }

    /** Your partner's shared copy, for People and their page (spec 19.3). Shows the saved one at once, then the fresh one. */
    fun loadView() = viewModelScope.launch {
        if (link.value == null && partner.observeLink().first() == null) { _view.value = null; return@launch }
        if (_view.value == null) partner.savedView()?.let { _view.value = PartnerView(it, offline = false) }
        _view.value = partner.partnerView()
    }

    fun clearMessage() { _message.value = null }

    private fun <T> act(block: suspend () -> PartnerResult<T>) = viewModelScope.launch {
        _busy.value = true
        val r = block()
        if (r is PartnerResult.Refused) _message.value = r.message
        _busy.value = false
    }

    private companion object {
        const val ALL = "all"
        const val ALL_NAME = "All spending"
    }
}
