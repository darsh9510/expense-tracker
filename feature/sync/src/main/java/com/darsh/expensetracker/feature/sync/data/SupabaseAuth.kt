package com.darsh.expensetracker.feature.sync.data

import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.feature.sync.domain.AuthSession
import org.json.JSONObject
import javax.inject.Inject

/** The cloud answered "no" (for example an expired sign-in). */
class CloudRefusedException(val code: Int, message: String) : Exception(message)

/** Supabase's sign-in service, over plain HTTPS (spec 7.2, D-24). */
class SupabaseAuth @Inject constructor(
    private val config: CloudConfig,
    private val http: HttpTransport,
) {
    private val base get() = config.supabaseUrl.trimEnd('/') + "/auth/v1"
    private fun headers(accessToken: String? = null) = buildMap {
        put("apikey", config.supabasePublishableKey)
        if (accessToken != null) put("Authorization", "Bearer $accessToken")
    }

    /** Swaps Google's ID token for a Supabase session. [nonce] is the raw one-time code. */
    suspend fun signInWithGoogle(idToken: String, nonce: String, now: Long): AuthSession {
        val body = JSONObject().put("provider", "google").put("id_token", idToken).put("nonce", nonce)
        return session(http.send("POST", "$base/token?grant_type=id_token", headers(), body.toString()), now)
    }

    /** Renews the access with the long-lived refresh token. */
    suspend fun refresh(refreshToken: String, now: Long): AuthSession {
        val body = JSONObject().put("refresh_token", refreshToken)
        return session(http.send("POST", "$base/token?grant_type=refresh_token", headers(), body.toString()), now)
    }

    /** Ends the session in the cloud too. Best effort: signing out on the phone works offline. */
    suspend fun logout(accessToken: String) {
        runCatching { http.send("POST", "$base/logout", headers(accessToken), "{}") }
    }

    private fun session(response: HttpResponse, now: Long): AuthSession {
        if (!response.ok) {
            val reason = runCatching { JSONObject(response.body).let { it.optString("msg").ifBlank { it.optString("error_description") }.ifBlank { it.optString("message") } } }.getOrNull()
            throw CloudRefusedException(response.code, reason?.ifBlank { null } ?: "the cloud answered ${response.code}")
        }
        val json = JSONObject(response.body)
        val user = json.getJSONObject("user")
        return AuthSession(
            userId = user.getString("id"),
            email = user.optString("email"),
            accessToken = json.getString("access_token"),
            refreshToken = json.getString("refresh_token"),
            expiresAtMs = now + json.optLong("expires_in", 3600) * 1000,
        )
    }
}
