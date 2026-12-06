package com.darsh.expensetracker.feature.sync.domain

import java.security.MessageDigest

/** A signed-in Supabase session (spec 7.2). */
data class AuthSession(
    val userId: String,
    val email: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtMs: Long,
)

/** What happened when you tried to sign in. */
sealed interface SignInResult {
    data class Success(val email: String) : SignInResult
    data object Cancelled : SignInResult
    data object Offline : SignInResult
    data object WrongAccount : SignInResult
    data class Failed(val reason: String) : SignInResult
}

/** Where the cloud account stands, for Settings. */
sealed interface AccountState {
    /** The build has no cloud settings (docs/CLOUD-SETUP.md not done yet). */
    data object NotSetUp : AccountState
    data object SignedOut : AccountState
    data class SignedIn(val email: String) : AccountState
}

/** The sign-in rules of spec 7.2. Pure, so they are tested without a phone. */
object SignInRules {
    /** Renew the access a minute before it runs out. */
    const val REFRESH_MARGIN_MS = 60_000L

    fun needsRefresh(expiresAtMs: Long, nowMs: Long): Boolean = expiresAtMs - nowMs < REFRESH_MARGIN_MS

    /** A phone's data belongs to the first account that signed in. Another account is refused. */
    fun mayUse(dataOwnerId: String, accountId: String): Boolean = dataOwnerId.isBlank() || dataOwnerId == accountId

    /** Google gets the SHA-256 of the one-time code; Supabase gets the code itself and checks they match. */
    fun hashNonce(raw: String): String =
        MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }

    fun message(result: SignInResult): String? = when (result) {
        is SignInResult.Success, SignInResult.Cancelled -> null
        SignInResult.Offline -> "You're offline. Try again when connected."
        SignInResult.WrongAccount -> "This phone's data belongs to another account. Sign in with that one."
        is SignInResult.Failed -> "Couldn't sign in: " + result.reason
    }
}
