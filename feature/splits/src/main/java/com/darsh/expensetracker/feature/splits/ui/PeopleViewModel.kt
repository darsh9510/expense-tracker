package com.darsh.expensetracker.feature.splits.ui

import kotlinx.coroutines.flow.first
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.data.PersonForm
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The People tab and the add / edit person screen (spec 3.1). */
@HiltViewModel
class PeopleViewModel @Inject constructor(
    private val repository: PeopleRepository,
    private val ledger: com.darsh.expensetracker.feature.splits.data.LedgerRepository,
) : ViewModel() {

    /** The "what's pending" message for one person, the same one their page copies (spec 18.6, People tab copy). */
    suspend fun pendingText(p: PersonItem): String {
        val history = ledger.observeHistory(p.id).first()
        val pending = com.darsh.expensetracker.feature.splits.domain.PendingList.between(history.map { it.line }.reversed())
        return com.darsh.expensetracker.feature.splits.domain.PendingList.copyText(p.name, pending)
    }


    /** Everyone, archived included, with balances. */
    val people: StateFlow<List<PersonItem>> =
        repository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _form = MutableStateFlow(PersonForm(""))
    val form: StateFlow<PersonForm> = _form.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    /** Why the last action didn't work, shown under the form. */
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _sameName = MutableStateFlow<String?>(null)
    /** "You already have a Rahul. Add another?" waiting for an answer. */
    val sameName: StateFlow<String?> = _sameName.asStateFlow()

    private var editingId: String? = null
    private var savedName: String? = null

    fun startNew() {
        editingId = null
        savedName = null
        _message.value = null
        _form.value = PersonForm("")
    }

    fun startEdit(id: String) {
        _message.value = null
        viewModelScope.launch {
            val p = repository.get(id) ?: return@launch
            editingId = id
            savedName = p.name
            _form.value = PersonForm(p.name, p.phone.orEmpty(), note = p.note.orEmpty())
        }
    }

    fun update(change: (PersonForm) -> PersonForm) {
        _form.value = change(_form.value)
        _message.value = null
    }

    /** Fills the form from the phone's contact picker. A name already typed is kept. */
    fun fillFromContact(contact: PickedContact) = update {
        it.copy(name = it.name.ifBlank { contact.name }, phone = contact.phone, contactKey = contact.lookupKey)
    }

    /** Saves the form. Asks first when the name is already taken, unless [confirmed]. */
    fun save(confirmed: Boolean = false, onSaved: () -> Unit) {
        val f = _form.value
        _sameName.value = null
        viewModelScope.launch {
            val nameChanged = !f.name.trim().equals(savedName?.trim(), ignoreCase = true)
            if (!confirmed && nameChanged) {
                repository.sameNameWarning(f.name, editingId)?.let { _sameName.value = it; return@launch }
            }
            repository.save(f, editingId).fold(onSuccess = { onSaved() }, onFailure = { _message.value = it.message })
        }
    }

    fun dismissSameName() {
        _sameName.value = null
    }

    fun archive(id: String, onDone: () -> Unit) = viewModelScope.launch {
        repository.archive(id).fold(onSuccess = { onDone() }, onFailure = { _message.value = it.message })
    }

    fun unarchive(id: String, onDone: () -> Unit) = viewModelScope.launch {
        repository.unarchive(id)
        onDone()
    }

    fun delete(id: String, onDone: () -> Unit) = viewModelScope.launch {
        repository.delete(id).fold(onSuccess = { onDone() }, onFailure = { _message.value = it.message })
    }
}
