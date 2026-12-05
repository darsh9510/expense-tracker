package com.darsh.expensetracker

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.AppLockPolicy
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

/**
 * App-wide state: whether the app is locked, and the settings shown in Settings.
 * The lock rules themselves are in AppLockPolicy (tested in core:common).
 */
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

    /** A screen a tapped reminder asked to open (spec 4.1), shown once the app is unlocked. */
    private val _openRoute = MutableStateFlow<String?>(null)
    val openRoute: StateFlow<String?> = _openRoute.asStateFlow()
    fun openRoute(route: String) { _openRoute.value = route }
    fun consumeOpenRoute() { _openRoute.value = null }

    // Starts locked, so nothing shows until the lock check has run.
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var wentToBackgroundAt: Long? = null

    val lockEnabled: StateFlow<Boolean> =
        settings.observeBoolean(Key.AppLockEnabled).stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Unfinished screens show only in the test build, and only with the switch on. */
    val showUnfinished: StateFlow<Boolean> =
        settings.observeBoolean(Key.DevShowUnfinished)
            .map { it && DevFeatures.AVAILABLE }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Called whenever the app comes to the front. */
    fun onAppStart(deviceSecure: Boolean, now: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            val shouldLock = AppLockPolicy.shouldLock(
                enabled = settings.getBoolean(Key.AppLockEnabled),
                deviceSecure = deviceSecure,
                wentToBackgroundAt = wentToBackgroundAt,
                now = now,
                timeoutMs = settings.getLong(Key.AppLockTimeoutSeconds) * 1000,
            )
            if (shouldLock) {
                _locked.value = true
            } else if (wentToBackgroundAt == null || !_locked.value) {
                _locked.value = false
            }
        }
    }

    /** Called whenever the app goes to the background. Only an unlocked app starts the timer. */
    fun onAppStop(now: Long = System.currentTimeMillis()) {
        if (!_locked.value) wentToBackgroundAt = now
    }

    fun onUnlocked() {
        _locked.value = false
    }

    fun setLockEnabled(enabled: Boolean) = viewModelScope.launch { settings.set(Key.AppLockEnabled, enabled.toString()) }

    fun setShowUnfinished(show: Boolean) = viewModelScope.launch { settings.set(Key.DevShowUnfinished, show.toString()) }
}
