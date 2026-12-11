package com.darsh.expensetracker.feature.splits.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.database.accounts.openingClash
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.splits.data.DebtRepository
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.EventRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import com.darsh.expensetracker.feature.splits.domain.Settle
import com.darsh.expensetracker.feature.splits.domain.SettleForm
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** The settle up screen (spec 3.8). */
@HiltViewModel
class SettleViewModel @Inject constructor(
    private val debts: DebtRepository,
    private val peopleRepo: PeopleRepository,
    private val eventRepo: EventRepository,
) : ViewModel() {

    /** Events a loan or settle up can belong to (spec 3.5). */
    val events: StateFlow<List<EventItem>> =
        eventRepo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val accounts: StateFlow<List<AccountWithBalance>> =
        debts.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** People to pick for a loan started from the + button (spec 3.6). */
    val people: StateFlow<List<PersonItem>> =
        peopleRepo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _form = MutableStateFlow<SettleForm?>(null)
    val form: StateFlow<SettleForm?> = _form.asStateFlow()

    /** Set when the date is before the account's opening date (spec 10.1). */
    val openingClash: StateFlow<OpeningDates.Clash?> =
        combine(_form, accounts) { f, list -> f?.let { list.openingClash(it.date, listOf(it.accountId)) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun useOpeningDate() {
        val c = openingClash.value ?: return
        update { it.copy(date = c.firstCountingDay.toString()) }
    }

    fun countFromEntryDate() = viewModelScope.launch {
        val c = openingClash.value ?: return@launch
        debts.moveOpeningDate(c.accounts.map { it.id }, c.entryDate.toString())
    }

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    /** The balance before this payment (an edited one's own effect left out). */
    private val _balance = MutableStateFlow(0L)
    val balance: StateFlow<Long> = _balance.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _warning = MutableStateFlow<String?>(null)
    /** "You will then owe Rahul ₹200", waiting for OK. */
    val warning: StateFlow<String?> = _warning.asStateFlow()

    private var editingId: String? = null

    fun startNew(personId: String) {
        editingId = null
        reset()
        viewModelScope.launch {
            val p = peopleRepo.get(personId) ?: return@launch
            _name.value = p.name
            _balance.value = p.balancePaise
            _form.value = Settle.start(personId, p.balancePaise, LocalDate.now().toString(), debts.observeAccounts().first().firstOrNull()?.id)
        }
    }

    /**
     * "Settle this event" (spec 3.5): the amount starts at what's open between you and the person for
     * [eventId], and the payment is marked with the event so the event's balance goes to zero.
     */
    fun startForEvent(personId: String, eventId: String) {
        editingId = null
        reset()
        viewModelScope.launch {
            val p = peopleRepo.get(personId) ?: return@launch
            val forEvent = eventRepo.observeSummary(eventId).first().people.firstOrNull { it.personId == personId }?.balancePaise ?: 0
            _name.value = p.name
            _balance.value = p.balancePaise
            _form.value = Settle.start(personId, forEvent, LocalDate.now().toString(), debts.observeAccounts().first().firstOrNull()?.id)
                .copy(eventId = eventId)
        }
    }

    /** A new loan (spec 3.6): [lend] or borrow, with [personId] or someone to pick. */
    fun startLoan(personId: String?, lend: Boolean) {
        editingId = null
        reset()
        viewModelScope.launch {
            val p = personId?.let { peopleRepo.get(it) }
            _name.value = p?.name.orEmpty()
            _balance.value = p?.balancePaise ?: 0
            _form.value = Settle.startLoan(p?.id, lend, LocalDate.now().toString(), debts.observeAccounts().first().firstOrNull()?.id)
        }
    }

    /** Picks who a loan is with. */
    fun pickPerson(id: String) = viewModelScope.launch {
        val p = peopleRepo.get(id) ?: return@launch
        _name.value = p.name
        _balance.value = p.balancePaise
        update { it.copy(personId = id) }
    }

    /** "New person" from the loan screen. */
    fun addPerson(name: String) = viewModelScope.launch {
        peopleRepo.save(PersonForm(name)).onSuccess { pickPerson(it) }.onFailure { _message.value = it.message }
    }

    fun startEdit(id: String) {
        editingId = id
        reset()
        viewModelScope.launch {
            val f = debts.loadSettle(id) ?: return@launch
            val p = peopleRepo.get(f.personId)
            _name.value = p?.name.orEmpty()
            _balance.value = (p?.balancePaise ?: 0) - debts.ownEffect(id)
            _form.value = f
        }
    }

    private fun reset() {
        _form.value = null
        _message.value = null
        _warning.value = null
    }

    fun update(change: (SettleForm) -> SettleForm) {
        _form.value = _form.value?.let(change)
        _message.value = null
    }

    /** Saves. Asks first when it pays more than is owed, unless [confirmed]. [onSaved] gets "Rahul paid ₹500 · …". */
    fun save(confirmed: Boolean = false, onSaved: (String) -> Unit) {
        val f = _form.value ?: return
        _warning.value = null
        Settle.error(f)?.let { _message.value = it; return }
        if (!confirmed) Settle.overpayWarning(_name.value, _balance.value, f)?.let { _warning.value = it; return }
        viewModelScope.launch {
            debts.saveSettle(editingId, f).fold(
                onSuccess = { onSaved(Settle.confirmation(_name.value, f, Settle.after(_balance.value, f))) },
                onFailure = { _message.value = it.message },
            )
        }
    }

    fun dismissWarning() {
        _warning.value = null
    }

    fun moveToTrash(onDone: () -> Unit) {
        val id = editingId ?: return
        viewModelScope.launch {
            debts.moveToTrash(id)
            onDone()
        }
    }

    /** Whether an entry opens on this screen (a settle up or a loan) rather than the usual entry screen. */
    suspend fun opensHere(entryId: String): Boolean = debts.loadSettle(entryId) != null
}
