package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.SavedEntry
import com.darsh.expensetracker.feature.transactions.data.TrashItem
import com.darsh.expensetracker.feature.transactions.domain.HistoryVersion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Edit history (spec 2.9) and Trash (spec 2.11). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val entries: EntryRepository,
    categories: CategoryRepository,
) : ViewModel() {

    private val entryId = MutableStateFlow<String?>(null)

    val versions: StateFlow<List<HistoryVersion>> = entryId
        .flatMapLatest { id -> if (id == null) flowOf(emptyList()) else entries.observeHistory(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Account and category names by id, archived ones included, for describing changes. */
    val names: StateFlow<Map<String, String>> =
        combine(entries.observeAllAccountNames(), categories.observe()) { accounts, cats -> accounts + cats.associate { it.id to it.name } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val trash: StateFlow<List<TrashItem>?> =
        entries.observeTrash().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun show(id: String) { entryId.value = id }

    fun restoreVersion(id: String, version: Int, onDone: (SavedEntry?) -> Unit) = viewModelScope.launch {
        onDone(entries.restoreVersion(id, version).getOrNull())
    }

    fun restore(id: String) = viewModelScope.launch { entries.restore(id) }
    fun deleteForever(id: String) = viewModelScope.launch { entries.deleteForever(id) }
    fun emptyTrash() = viewModelScope.launch { entries.emptyTrash() }
}
