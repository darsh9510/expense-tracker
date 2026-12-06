package com.darsh.expensetracker.feature.sync.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.SyncEngine
import com.darsh.expensetracker.feature.sync.work.SyncScheduler
import com.darsh.expensetracker.feature.sync.domain.AccountState
import com.darsh.expensetracker.feature.sync.domain.SignInResult
import com.darsh.expensetracker.feature.sync.domain.SignInRules
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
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
    engine: SyncEngine,
) : ViewModel() {
    /** Changes waiting to go up (specs 7.4 and 7.7). */
    val pending: StateFlow<Int> = engine.observePendingCount().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /** Changes waiting while signed in: the app then asks for a sync a few seconds later (spec 7.4). */
    @OptIn(FlowPreview::class)
    val needsSync: Flow<Boolean> = combine(engine.observePendingCount(), auth.observeState()) { count, state ->
        count > 0 && state is AccountState.SignedIn
    }.debounce(3_000)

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

    fun signOut() = viewModelScope.launch {
        auth.signOut()
        _message.value = "Signed out. Your data stays on this phone."
    }
}
