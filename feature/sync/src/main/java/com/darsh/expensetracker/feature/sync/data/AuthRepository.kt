package com.darsh.expensetracker.feature.sync.data

import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.feature.sync.domain.AccountState
import com.darsh.expensetracker.feature.sync.domain.AuthSession
import com.darsh.expensetracker.feature.sync.domain.SignInResult
import com.darsh.expensetracker.feature.sync.domain.SignInRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Your cloud account (spec 7.2): signing in with Google, staying signed in, and signing out.
 * The session is kept in `settings` with scope DEVICE, inside the encrypted database, and never syncs.
 */
@Singleton
class AuthRepository @Inject constructor(
    private val config: CloudConfig,
    private val auth: SupabaseAuth,
    private val settings: SettingsStore,
) {
    private val lock = Mutex()

    fun observeState(): Flow<AccountState> =
        if (!config.isSetUp) flowOf(AccountState.NotSetUp)
        else combine(settings.observeString(Key.CloudRefreshToken), settings.observeString(Key.CloudEmail)) { token, email ->
            if (token.isBlank()) AccountState.SignedOut else AccountState.SignedIn(email)
        }

    suspend fun isSignedIn(): Boolean = config.isSetUp && settings.getString(Key.CloudRefreshToken).isNotBlank()

    /** The account this phone's data belongs to, or blank before the first sign-in. */
    suspend fun dataOwnerId(): String = settings.getString(Key.DataOwnerId)

    suspend fun userId(): String = settings.getString(Key.CloudUserId)

    /** Finishes a sign-in with Google's ID token and the raw one-time code sent with it. */
    suspend fun signIn(idToken: String, rawNonce: String, now: Long = System.currentTimeMillis()): SignInResult = lock.withLock {
        val session = try {
            auth.signInWithGoogle(idToken, rawNonce, now)
        } catch (e: OfflineException) {
            return@withLock SignInResult.Offline
        } catch (e: CloudRefusedException) {
            return@withLock SignInResult.Failed(e.message ?: "the cloud refused")
        }
        if (!SignInRules.mayUse(settings.getString(Key.DataOwnerId), session.userId)) {
            auth.logout(session.accessToken)
            return@withLock SignInResult.WrongAccount
        }
        save(session)
        if (settings.getString(Key.DataOwnerId).isBlank()) settings.set(Key.DataOwnerId, session.userId)
        SignInResult.Success(session.email)
    }

    /**
     * A working access token, renewed first if it is about to run out.
     * Null when signed out, or when the cloud no longer accepts the sign-in (you then sign in again).
     * Throws [OfflineException] when the cloud can't be reached.
     */
    suspend fun accessToken(now: Long = System.currentTimeMillis()): String? = lock.withLock {
        val refresh = settings.getString(Key.CloudRefreshToken)
        if (!config.isSetUp || refresh.isBlank()) return@withLock null
        val current = settings.getString(Key.CloudAccessToken)
        if (current.isNotBlank() && !SignInRules.needsRefresh(settings.getLong(Key.CloudExpiresAt), now)) return@withLock current
        try {
            auth.refresh(refresh, now).also { save(it) }.accessToken
        } catch (e: CloudRefusedException) {
            if (e.code in 400..499) clearSession()
            null
        }
    }

    /**
     * Renews the access now, even if it looks current: for when the cloud refused it (spec 8.6).
     * Null when signed out or the sign-in is no longer accepted. Throws [OfflineException] when offline.
     */
    suspend fun renewAccessToken(now: Long = System.currentTimeMillis()): String? = lock.withLock {
        val refresh = settings.getString(Key.CloudRefreshToken)
        if (!config.isSetUp || refresh.isBlank()) return@withLock null
        try {
            auth.refresh(refresh, now).also { save(it) }.accessToken
        } catch (e: CloudRefusedException) {
            if (e.code in 400..499) clearSession()
            null
        }
    }

    /** Stops syncing. Your data stays on the phone, and it still belongs to this account. */
    suspend fun signOut() = lock.withLock {
        settings.getString(Key.CloudAccessToken).takeIf { it.isNotBlank() }?.let { auth.logout(it) }
        clearSession()
    }

    private suspend fun save(s: AuthSession) {
        settings.set(Key.CloudUserId, s.userId)
        settings.set(Key.CloudEmail, s.email)
        settings.set(Key.CloudAccessToken, s.accessToken)
        settings.set(Key.CloudExpiresAt, s.expiresAtMs.toString())
        settings.set(Key.CloudRefreshToken, s.refreshToken)
    }

    private suspend fun clearSession() {
        listOf(Key.CloudAccessToken, Key.CloudRefreshToken, Key.CloudEmail).forEach { settings.set(it, "") }
        settings.set(Key.CloudExpiresAt, "0")
    }
}
