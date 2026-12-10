package com.darsh.expensetracker.feature.splits.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.EventBillRow
import com.darsh.expensetracker.feature.splits.data.EventForm
import com.darsh.expensetracker.feature.splits.data.EventRepository
import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.EventSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Events list, one event's screen, and the add / edit event screen (spec 3.5). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class EventsViewModel @Inject constructor(private val repository: EventRepository) : ViewModel() {

    val events: StateFlow<List<EventItem>> =
        repository.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val openId = MutableStateFlow<String?>(null)

    fun open(id: String) {
        openId.value = id
    }

    val summary: StateFlow<EventSummary?> = openId.flatMapLatest { id -> if (id == null) emptyFlow() else repository.observeSummary(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val bills: StateFlow<List<EventBillRow>> = openId.flatMapLatest { id -> if (id == null) emptyFlow() else repository.observeBills(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ----- Add / edit -----

    private val _form = MutableStateFlow(EventForm())
    val form: StateFlow<EventForm> = _form.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private var editingId: String? = null

    fun startNew() {
        editingId = null
        _message.value = null
        _form.value = EventForm()
    }

    fun startEdit(id: String) {
        _message.value = null
        viewModelScope.launch {
            val e = repository.get(id) ?: return@launch
            editingId = id
            _form.value = EventForm(e.name, e.startDate, e.endDate, e.note.orEmpty())
        }
    }

    fun update(change: (EventForm) -> EventForm) {
        _form.value = change(_form.value)
        _message.value = null
    }

    fun save(onSaved: (String) -> Unit) = viewModelScope.launch {
        repository.save(_form.value, editingId).fold(onSuccess = onSaved, onFailure = { _message.value = it.message })
    }

    fun setArchived(id: String, archived: Boolean) = viewModelScope.launch { repository.setArchived(id, archived) }

    /** For the delete question: how many entries the event has. */
    fun entryCount(id: String, onCount: (Int) -> Unit) = viewModelScope.launch { onCount(repository.entryCount(id)) }

    fun delete(id: String, alsoEntries: Boolean, onDone: () -> Unit) = viewModelScope.launch {
        repository.delete(id, alsoEntries)
        onDone()
    }
}
