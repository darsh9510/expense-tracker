package com.darsh.expensetracker.feature.accounts.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.CardView
import com.darsh.expensetracker.core.database.CreditCardStore
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.accounts.data.AccountRepository
import com.darsh.expensetracker.feature.accounts.domain.AccountForm
import com.darsh.expensetracker.feature.accounts.domain.AccountType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val defaults: com.darsh.expensetracker.core.database.accounts.DefaultAccount,
) : ViewModel() {

    /** The account new entries and quick add start with (spec 9.8). Empty when none is chosen. */
    val defaultId: StateFlow<String> = defaults.observeDefault().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** Makes [id] the default account, from the account's own screen (Darsh, 11 Dec 2026). */
    fun setDefault(id: String) = viewModelScope.launch { defaults.setDefault(id) }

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

    private val _message = MutableStateFlow<String?>(null)
    /** An error or warning to show under the form. */
    val message: StateFlow<String?> = _message.asStateFlow()

    fun startNew() {
        _editingId.value = null
        _message.value = null
        _form.value = AccountForm(openingDate = LocalDate.now().toString(), icon = "Bank")
    }

    fun startEdit(id: String) {
        _message.value = null
        viewModelScope.launch {
            val a = repository.get(id) ?: return@launch
            _editingId.value = id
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
