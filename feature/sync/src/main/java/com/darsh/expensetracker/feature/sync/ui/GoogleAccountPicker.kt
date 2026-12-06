package com.darsh.expensetracker.feature.sync.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.darsh.expensetracker.feature.sync.domain.SignInRules
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.util.UUID

/** What Android's Google account picker gave back. */
sealed interface PickedAccount {
    /** [rawNonce] is the one-time code whose hash was sent to Google; Supabase checks it. */
    data class Token(val idToken: String, val rawNonce: String) : PickedAccount
    data object Cancelled : PickedAccount
    data class Failed(val reason: String) : PickedAccount
}

/** Opens Android's own Google account picker (Credential Manager) and returns Google's ID token (spec 7.2). */
object GoogleAccountPicker {
    suspend fun pick(context: Context, webClientId: String): PickedAccount {
        val rawNonce = UUID.randomUUID().toString()
        val option = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
            .setNonce(SignInRules.hashNonce(rawNonce))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        return try {
            val credential = CredentialManager.create(context).getCredential(context, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                PickedAccount.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken, rawNonce)
            } else {
                PickedAccount.Failed("Google didn't return an account")
            }
        } catch (e: GetCredentialCancellationException) {
            PickedAccount.Cancelled
        } catch (e: NoCredentialException) {
            PickedAccount.Failed("no Google account on this phone")
        } catch (e: GetCredentialException) {
            PickedAccount.Failed(e.message ?: "Google sign-in failed")
        }
    }
}
