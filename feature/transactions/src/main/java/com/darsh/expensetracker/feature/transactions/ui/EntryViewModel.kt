package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.SavedEntry
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.TagItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** The add / edit entry screen (spec 2.4). */
@HiltViewModel
class EntryViewModel @Inject constructor(
    private val entries: EntryRepository,
    categories: CategoryRepository,
    tags: TagRepository,
) : ViewModel() {

    val categories: StateFlow<List<CategoryItem>> =
        categories.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> =
        entries.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allTags: StateFlow<List<TagItem>> =
        tags.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _form = MutableStateFlow(EntryForm(date = today()))
    val form: StateFlow<EntryForm> = _form.asStateFlow()

    /** The form as it was opened, to tell whether there are unsaved changes. */
    private var opened: EntryForm = _form.value

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _loadedId = MutableStateFlow<String?>(LOADING)
    /** Which entry the form holds: null for a new one. Screens wait for this before showing the form. */
    val loadedId: StateFlow<String?> = _loadedId.asStateFlow()

    val hasChanges: Boolean get() = _form.value != opened

    fun start(id: String?) {
        _message.value = null
        _loadedId.value = LOADING
        viewModelScope.launch {
            val f = if (id == null) {
                val active = entries.observeAccounts().first()
                val last = entries.lastAccountId()?.takeIf { l -> active.any { it.id == l } }
                EntryForm(date = today(), time = LocalTime.now().format(TIME), accountId = last ?: active.firstOrNull()?.id)
            } else {
                entries.load(id) ?: EntryForm(date = today())
            }
            opened = f
            _form.value = f
            _loadedId.value = id
        }
    }

    fun update(change: (EntryForm) -> EntryForm) {
        _form.value = change(_form.value)
        _message.value = null
    }

    /** Saves. Calls [onSaved] with what changed (for Undo) only when the form was valid. */
    fun save(id: String?, onSaved: (SavedEntry) -> Unit) = viewModelScope.launch {
        entries.save(id, _form.value)
            .onSuccess { opened = _form.value; onSaved(it) }
            .onFailure { _message.value = it.message }
    }

    fun undo(saved: SavedEntry) = viewModelScope.launch { entries.undo(saved) }

    fun moveToTrash(id: String, onDone: () -> Unit) = viewModelScope.launch {
        entries.moveToTrash(id)
        onDone()
    }

    companion object {
        private const val LOADING = "loading"
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        fun today(): String = LocalDate.now().toString()
    }
}
