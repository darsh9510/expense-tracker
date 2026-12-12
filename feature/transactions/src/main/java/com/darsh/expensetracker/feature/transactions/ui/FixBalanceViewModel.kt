package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.AmountSum
import com.darsh.expensetracker.core.common.BalanceFix
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.designsystem.SavedGlow
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/**
 * Fix a wrong balance (spec 13.2). For a new fix you type the real balance; opening a fix you made shows its
 * amount and direction to change, or Move to Trash.
 */
@HiltViewModel
class FixBalanceViewModel @Inject constructor(
    private val entries: EntryRepository,
    accounts: AccountDao,
) : ViewModel() {

    /** What the form holds. [editingId] is set when an existing fix is open. */
    data class Form(
        val accountId: String? = null,
        val editingId: String? = null,
        val amountText: String = "",
        val direction: String = "OUT",
        val note: String = "Balance fix",
        val date: String = LocalDate.now().toString(),
    )

    private val _form = MutableStateFlow(Form())
    val form: StateFlow<Form> = _form.asStateFlow()

    /** The account being fixed, with its live balance. */
    val account: StateFlow<AccountWithBalance?> = combine(accounts.observeWithBalances(), _form) { list, f -> list.firstOrNull { it.id == f.accountId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun startNew(accountId: String) {
        if (_form.value.accountId == accountId && _form.value.editingId == null) return
        _form.value = Form(accountId = accountId)
    }

    fun startEdit(entryId: String) = viewModelScope.launch {
        if (_form.value.editingId == entryId) return@launch
        val t = entries.loadBalanceFix(entryId) ?: return@launch
        _form.value = Form(
            accountId = t.accountId, editingId = t.id, amountText = com.darsh.expensetracker.feature.transactions.domain.EntryForm.amountText(t.amountPaise),
            direction = t.direction ?: "OUT", note = t.note.orEmpty(), date = t.date,
        )
    }

    fun setAmount(text: String) { _form.value = _form.value.copy(amountText = text) }
    fun setDirection(direction: String) { _form.value = _form.value.copy(direction = direction) }
    fun setNote(note: String) { _form.value = _form.value.copy(note = note) }

    /** The fix Save will add, or null when nothing would change (spec 13.2). */
    fun fixFor(f: Form, a: AccountWithBalance?): BalanceFix.Fix? {
        val typed = AmountSum.paise(f.amountText) ?: return null
        if (f.editingId != null) return if (typed > 0) BalanceFix.Fix(f.direction, typed) else null
        if (a == null || f.amountText.isBlank()) return null
        return BalanceFix.of(a.balancePaise, BalanceFix.realBalance(typed, a.type == "CREDIT_CARD"))
    }

    fun save(onDone: () -> Unit) = viewModelScope.launch {
        val f = _form.value
        val fix = fixFor(f, account.value) ?: return@launch
        val accountId = f.accountId ?: return@launch
        val id = entries.saveBalanceFix(f.editingId, accountId, fix.direction, fix.amountPaise, f.date, f.note)
        SavedGlow.mark(id, f.date)
        onDone()
    }

    fun moveToTrash(onDone: () -> Unit) = viewModelScope.launch {
        _form.value.editingId?.let { entries.moveToTrash(it) }
        onDone()
    }

    /** Whether [entryId] is a balance fix, so it opens here instead of the usual entry pages. */
    suspend fun opensHere(entryId: String): Boolean = entries.loadBalanceFix(entryId) != null
}
