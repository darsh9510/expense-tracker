package com.darsh.expensetracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** App-wide state: screens a notification asked to open, and the settings shown in Settings. */
@HiltViewModel
class AppViewModel @Inject constructor(
    private val settings: SettingsStore,
    categories: CategoryRepository,
) : ViewModel() {

    init {
        // The starting categories are created on first launch (spec 2.2). Later launches do nothing.
        viewModelScope.launch { categories.ensureStarterSet() }
    }

    private val _openRecurring = MutableStateFlow<Pair<String, String>?>(null)
    /** A "Remind me" notification that was tapped: (rule id, date) of the entry to open (spec 2.7). */
    val openRecurring: StateFlow<Pair<String, String>?> = _openRecurring.asStateFlow()

    fun openRecurring(ruleId: String, date: String) { _openRecurring.value = ruleId to date }

    fun consumeOpenRecurring() { _openRecurring.value = null }

    /** A screen a tapped reminder asked to open (spec 4.1), shown when the app opens. */
    private val _openRoute = MutableStateFlow<String?>(null)
    val openRoute: StateFlow<String?> = _openRoute.asStateFlow()
    fun openRoute(route: String) { _openRoute.value = route }
    fun consumeOpenRoute() { _openRoute.value = null }

    /** Unfinished screens show only in the test build, and only with the switch on. */
    val showUnfinished: StateFlow<Boolean> =
        settings.observeBoolean(Key.DevShowUnfinished)
            .map { it && DevFeatures.AVAILABLE }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun setShowUnfinished(show: Boolean) = viewModelScope.launch { settings.set(Key.DevShowUnfinished, show.toString()) }

    /** Settings > AI: write a review of last month on the 1st (spec 8.3). */
    val aiMonthlyReview: StateFlow<Boolean> =
        settings.observeBoolean(Key.AiMonthlyReview).stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun setAiMonthlyReview(on: Boolean) = viewModelScope.launch { settings.set(Key.AiMonthlyReview, on.toString()) }
}
