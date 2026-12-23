package com.darsh.expensetracker.feature.splits.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.ChaseReminders
import com.darsh.expensetracker.feature.splits.data.ChaseRepository
import com.darsh.expensetracker.feature.splits.data.LedgerRepository
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.darsh.expensetracker.feature.splits.data.PeopleRepository
import com.darsh.expensetracker.feature.splits.domain.HistoryItem
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** One person's screen: their balance and history (spec 3.7). */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PersonViewModel @Inject constructor(people: PeopleRepository, ledger: LedgerRepository, private val chase: ChaseRepository) : ViewModel() {
    private val personId = MutableStateFlow<String?>(null)

    fun open(id: String) {
        personId.value = id
    }

    val person: StateFlow<PersonItem?> = personId.flatMapLatest { id ->
        if (id == null) emptyFlow() else people.observeAll().map { list -> list.firstOrNull { it.id == id } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val history: StateFlow<List<HistoryItem>> = personId.flatMapLatest { id ->
        if (id == null) emptyFlow() else ledger.observeHistory(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** What's pending both ways, item by item (spec 18.6). */
    val pending: StateFlow<com.darsh.expensetracker.feature.splits.domain.Pending?> =
        history.map { h -> com.darsh.expensetracker.feature.splits.domain.PendingList.between(h.map { it.line }.reversed()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun today(): LocalDate = LocalDate.now()

    /** This person's chase reminder day, if one is still to come (spec 14.4). */
    val chaseDay: StateFlow<LocalDate?> = personId.flatMapLatest { id ->
        if (id == null) emptyFlow() else chase.observe().map { ChaseReminders.shown(it, id, today()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setChase(day: LocalDate) {
        val id = personId.value ?: return
        viewModelScope.launch { chase.set(id, day) }
    }

    fun removeChase() {
        val id = personId.value ?: return
        viewModelScope.launch { chase.remove(id) }
    }
}
