package com.darsh.expensetracker.feature.sync.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.SyncProgress
import com.darsh.expensetracker.feature.sync.domain.RestoreResult
import com.darsh.expensetracker.feature.sync.domain.SyncRules
import com.darsh.expensetracker.feature.sync.data.SyncEngine
import com.darsh.expensetracker.feature.sync.work.SyncScheduler
import com.darsh.expensetracker.feature.sync.domain.AccountState
import com.darsh.expensetracker.feature.sync.domain.SignInResult
import com.darsh.expensetracker.feature.sync.domain.SignInRules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Settings > Cloud sync (specs 7.2 and 7.7). */
@HiltViewModel
class CloudViewModel @Inject constructor(
    private val config: CloudConfig,
    private val auth: AuthRepository,
    private val engine: SyncEngine,
    private val settings: SettingsStore,
) : ViewModel() {
    /** A running sync's progress, or null (specs 7.6 and 7.7). */
    val progress: StateFlow<SyncProgress?> = engine.progress

    /**
     * Whether to show the fresh-install screen (spec 7.6): cloud set up, not answered yet, never signed in,
     * and nothing entered on this phone. Null while checking.
     */
    val showWelcome: StateFlow<Boolean?> = combine(settings.observeString(Key.WelcomeDone), settings.observeString(Key.DataOwnerId)) { done, owner ->
        config.isSetUp && done != "true" && owner.isBlank() && !engine.phoneHasOwnData()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Changes waiting to go up (specs 7.4 and 7.7). */
    val pending: StateFlow<Int> = engine.observePendingCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Changes waiting while signed in: the app then asks for a sync a few seconds later (spec 7.4). */
    @OptIn(FlowPreview::class)
    val needsSync: Flow<Boolean> = combine(engine.observePendingCount(), auth.observeState()) { count, state ->
        count > 0 && state is AccountState.SignedIn
    }.debounce(3_000)

    /** When the last sync finished without a problem, in milliseconds, or 0 (spec 7.7). */
    val lastOkAt: StateFlow<Long> = settings.observeString(Key.SyncLastOkAt).map { it.toLongOrNull() ?: 0L }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    /** Why the last sync failed, or blank (spec 7.7). */
    val lastError: StateFlow<String> = settings.observeString(Key.SyncLastError)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    val account: StateFlow<AccountState?> = auth.observeState().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** [context] must be the screen's activity, which the account picker opens over. */
    fun signIn(context: Context) {
        if (_busy.value) return
        _busy.value = true
        _message.value = null
        viewModelScope.launch {
            val result = when (val picked = GoogleAccountPicker.pick(context, config.googleWebClientId)) {
                is PickedAccount.Token -> auth.signIn(picked.idToken, picked.rawNonce)
                PickedAccount.Cancelled -> SignInResult.Cancelled
                is PickedAccount.Failed -> SignInResult.Failed(picked.reason)
            }
            _message.value = SignInRules.message(result)
            if (result is SignInResult.Success) SyncScheduler.soon(context.applicationContext, delaySeconds = 0)
            _busy.value = false
        }
    }

    /** Fresh install: sign in and bring everything back from the cloud (spec 7.6). */
    fun restore(context: Context) {
        if (_busy.value) return
        _busy.value = true
        _message.value = null
        viewModelScope.launch {
            val signIn = when (val picked = GoogleAccountPicker.pick(context, config.googleWebClientId)) {
                is PickedAccount.Token -> auth.signIn(picked.idToken, picked.rawNonce)
                PickedAccount.Cancelled -> SignInResult.Cancelled
                is PickedAccount.Failed -> SignInResult.Failed(picked.reason)
            }
            if (signIn !is SignInResult.Success) {
                _message.value = SignInRules.message(signIn)
                _busy.value = false
                return@launch
            }
            when (val r = engine.restore()) {
                RestoreResult.NothingToRestore -> _message.value = "Nothing to restore yet. You're signed in, and new entries will be backed up."
                is RestoreResult.Finished -> SyncRules.errorText(r.sync).takeIf { it.isNotBlank() }?.let {
                    _message.value = "$it. The rest will download when the app next syncs."
                }
            }
            settings.set(Key.WelcomeDone, "true")
            _busy.value = false
        }
    }

    /** Fresh install: use the app without an account. Sign in later from Settings. */
    fun startWithoutAccount() = viewModelScope.launch { settings.set(Key.WelcomeDone, "true") }

    /** The Sync now button (spec 7.7): runs straight away, the result shows in the status lines. */
    fun syncNow() {
        if (engine.progress.value != null) return
        viewModelScope.launch { engine.run() }
    }

    fun signOut() = viewModelScope.launch {
        auth.signOut()
        _message.value = "Signed out. Your data stays on this phone."
    }
}
