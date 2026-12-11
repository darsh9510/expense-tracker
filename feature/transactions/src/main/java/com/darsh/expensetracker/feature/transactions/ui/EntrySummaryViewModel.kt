package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.EntrySummaries
import com.darsh.expensetracker.feature.transactions.domain.EntrySummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The read-only summary page an entry opens to (spec 10.4 item 2). */
@HiltViewModel
class EntrySummaryViewModel @Inject constructor(
    private val entries: EntryRepository,
    private val categories: CategoryRepository,
    private val people: PeopleRepository,
) : ViewModel() {

    /** What the page shows. [State.Gone] when the entry was deleted or moved to Trash. */
    sealed interface State {
        data object Loading : State
        data object Gone : State
        data class Shown(val summary: EntrySummary) : State
    }

    private val _state = MutableStateFlow<State>(State.Loading)
    val state: StateFlow<State> = _state.asStateFlow()

    /** Reads the entry afresh, so coming back from Edit shows the saved changes. */
    fun show(id: String) = viewModelScope.launch {
        val current = (_state.value as? State.Shown)?.summary
        if (current?.id != id) _state.value = State.Loading
        val rows = entries.summaryRows(id)
        _state.value = if (rows == null) State.Gone else State.Shown(
            EntrySummaries.build(
                rows,
                categories.observe().first(),
                entries.observeAllAccountNames().first(),
                people.observeAll().first().associate { it.id to it.name },
            ),
        )
    }
}
