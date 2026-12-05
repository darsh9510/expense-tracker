package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.SavedEntry
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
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

    private val _recentExpenses = MutableStateFlow<List<TransactionEntity>>(emptyList())
    /** Expenses a refund can be linked to (spec 2.6). */
    val recentExpenses: StateFlow<List<TransactionEntity>> = _recentExpenses.asStateFlow()

    /** For an expense being edited: (refunded so far, expense amount), to show "Refunded ₹499 of ₹1,999". */
    private val _refundInfo = MutableStateFlow<Pair<Long, Long>?>(null)
    val refundInfo: StateFlow<Pair<Long, Long>?> = _refundInfo.asStateFlow()

    /** Opens a new entry ([id] null) or an existing one. [refundOf] starts a refund of that expense. */
    fun start(id: String?, refundOf: String? = null) {
        _message.value = null
        _loadedId.value = LOADING
        _refundInfo.value = null
        viewModelScope.launch {
            _recentExpenses.value = entries.recentExpenses()
            val f = if (id == null) {
                val active = entries.observeAccounts().first()
                val last = entries.lastAccountId()?.takeIf { l -> active.any { it.id == l } }
                val blank = EntryForm(date = today(), time = LocalTime.now().format(TIME), accountId = last ?: active.firstOrNull()?.id)
                if (refundOf != null) refundFormFor(blank, refundOf) else blank
            } else {
                entries.load(id) ?: EntryForm(date = today())
            }
            if (id != null && f.type == EntryType.EXPENSE) {
                entries.get(id)?.let { _refundInfo.value = entries.refundedSoFar(id) to it.amountPaise }
            }
            opened = f
            _form.value = f
            _loadedId.value = id
        }
    }

    /** A refund of [expenseId]: the amount starts at what is left to refund, and it can be lowered (spec 2.6). */
    private suspend fun refundFormFor(base: EntryForm, expenseId: String): EntryForm {
        val e = entries.get(expenseId) ?: return base.withType(EntryType.REFUND)
        if (_recentExpenses.value.none { it.id == e.id }) _recentExpenses.value = listOf(e) + _recentExpenses.value
        val left = e.amountPaise - entries.refundedSoFar(expenseId)
        return base.withType(EntryType.REFUND).copy(refundOfId = e.id, amountText = EntryForm.amountText(left.coerceAtLeast(0)))
    }

    /** Links the refund being written to an expense, or to none (cashback). */
    fun pickRefundOf(expenseId: String?) = viewModelScope.launch {
        val f = _form.value
        _form.value = if (expenseId == null) f.copy(refundOfId = null)
        else if (f.amountText.isBlank()) refundFormFor(f, expenseId).copy(note = f.note, tags = f.tags, date = f.date, time = f.time)
        else f.copy(refundOfId = expenseId)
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

    /** Moves the entry to Trash and hands back what happened, so the bar can offer Undo (spec 2.10). */
    fun moveToTrash(id: String, onDone: (SavedEntry?) -> Unit) = viewModelScope.launch {
        onDone(entries.moveToTrash(id))
    }

    companion object {
        private const val LOADING = "loading"
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
        fun today(): String = LocalDate.now().toString()
    }
}
