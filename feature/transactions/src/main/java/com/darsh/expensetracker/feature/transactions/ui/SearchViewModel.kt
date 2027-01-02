package com.darsh.expensetracker.feature.transactions.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.Search
import com.darsh.expensetracker.feature.transactions.domain.SearchForm
import com.darsh.expensetracker.feature.transactions.domain.SearchResults
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** The search screen (spec 2.12). Results follow the form as you type, after a short pause. */
@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(entries: EntryRepository) : ViewModel() {

    private val _form = MutableStateFlow(SearchForm())
    val form: StateFlow<SearchForm> = _form.asStateFlow()

    /** Null while nothing is typed or a filter is wrong. */
    val results: StateFlow<SearchResults?> = _form
        .debounce(250)
        .map(Search::request)
        .distinctUntilChanged()
        .flatMapLatest { request -> if (request == null) flowOf(null) else entries.search(request).map(Search::results) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Accounts offered in the filters, id and name (spec 21.4). */
    val accounts: StateFlow<List<Pair<String, String>>> = entries.observeAccountsToFilter()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Whether the filters are unfolded. Kept here so that coming back from an entry finds them as they were left. */
    private val _filtersOpen = MutableStateFlow(false)
    val filtersOpen: StateFlow<Boolean> = _filtersOpen.asStateFlow()

    fun openFilters(open: Boolean) { _filtersOpen.value = open }

    fun update(change: (SearchForm) -> SearchForm) { _form.value = change(_form.value) }

    fun clear() { _form.value = SearchForm() }
}
