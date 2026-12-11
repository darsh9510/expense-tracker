package com.darsh.expensetracker.feature.accounts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.CardView
import com.darsh.expensetracker.core.database.CreditCardStore
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.dao.EarlyEntry
import com.darsh.expensetracker.feature.accounts.data.AccountRepository
import com.darsh.expensetracker.feature.accounts.domain.AccountForm
import com.darsh.expensetracker.feature.accounts.domain.AccountType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val repository: AccountRepository,
    private val cards: CreditCardStore,
) : ViewModel() {

    val accounts: StateFlow<List<AccountWithBalance>> =
        repository.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Cards with a cycle, by account id (spec 4.2). */
    val cardViews: StateFlow<Map<String, CardView>> =
        cards.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    // ----- The add / edit screen -----

    private val _form = MutableStateFlow(AccountForm(openingDate = LocalDate.now().toString(), icon = "Bank"))
    val form: StateFlow<AccountForm> = _form.asStateFlow()

    private val _editingId = MutableStateFlow<String?>(null)
    val editingId: StateFlow<String?> = _editingId.asStateFlow()

    private val _early = MutableStateFlow<List<EarlyEntry>>(emptyList())
    /** Live entries dated before the opening date in the form (spec 10.1). */
    val early: StateFlow<List<EarlyEntry>> = _early.asStateFlow()

    /** The opening date as saved, to tell "already before it" from "this new date would leave out". */
    private val _savedOpening = MutableStateFlow<String?>(null)
    val savedOpening: StateFlow<String?> = _savedOpening.asStateFlow()

    init {
        // Re-read whenever the account, the date in the form, or any balance changes (an entry was added or moved).
        viewModelScope.launch {
            combine(_editingId, _form.map { it.openingDate }.distinctUntilChanged(), accounts) { id, date, _ -> id to date }
                .collectLatest { (id, date) -> _early.value = if (id == null) emptyList() else repository.entriesBefore(id, date) }
        }
    }

    /** "Count them from 1 Dec": moves the saved opening date back to the earliest early entry (spec 10.1). */
    fun countFromEarliest() = viewModelScope.launch {
        val id = _editingId.value ?: return@launch
        val first = _early.value.firstOrNull()?.date ?: return@launch
        repository.moveOpeningDate(id, first)
        _savedOpening.value = first
        _form.value = _form.value.copy(openingDate = first)
    }

    private val _message = MutableStateFlow<String?>(null)
    /** An error or warning to show under the form. */
    val message: StateFlow<String?> = _message.asStateFlow()

    fun startNew() {
        _editingId.value = null
        _savedOpening.value = null
        _message.value = null
        _form.value = AccountForm(openingDate = LocalDate.now().toString(), icon = "Bank")
    }

    fun startEdit(id: String) {
        _message.value = null
        viewModelScope.launch {
            val a = repository.get(id) ?: return@launch
            _editingId.value = id
            _savedOpening.value = a.openingDate
            val c = cards.forAccount(id)?.let { AccountForm.Cycle(it.statementDay, it.dueDay, it.creditLimitPaise) }
            _form.value = AccountForm.fromSaved(a.name, AccountType.from(a.type), a.icon, a.color, a.openingBalancePaise, a.openingDate, c)
        }
    }

    fun update(change: (AccountForm) -> AccountForm) {
        _form.value = change(_form.value)
        val name = _form.value.name
        viewModelScope.launch {
            _message.value = if (name.isNotBlank() && repository.isNameTaken(name, _editingId.value)) {
                "You already have an account called \"${name.trim()}\". You can still save it."
            } else {
                null
            }
        }
    }

    /** Saves the form. Calls [onSaved] only when it was valid. */
    fun save(onSaved: () -> Unit) {
        val f = _form.value
        when (val result = f.validate()) {
            is AccountForm.Result.Invalid -> _message.value = result.message
            is AccountForm.Result.Valid -> viewModelScope.launch {
                val id = repository.save(_editingId.value, result.name, f.type, f.icon, f.color, result.openingBalancePaise, f.openingDate)
                if (f.type == AccountType.CREDIT_CARD || cards.forAccount(id) != null) {
                    cards.save(id, result.cycle?.statementDay, result.cycle?.dueDay, result.cycle?.limitPaise)
                }
                onSaved()
            }
        }
    }

    fun setArchived(id: String, archived: Boolean) = viewModelScope.launch { repository.setArchived(id, archived) }

    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        if (repository.delete(id)) onDone() else _message.value = "This account has entries, so it can only be archived."
    }

    fun move(id: String, up: Boolean) = viewModelScope.launch { repository.move(id, up) }

    /** The card due reminder (spec 4.3): [days] before the due date, or null for off. */
    fun setCardReminder(accountId: String, days: Int?) = viewModelScope.launch { cards.setReminder(accountId, days) }
}
