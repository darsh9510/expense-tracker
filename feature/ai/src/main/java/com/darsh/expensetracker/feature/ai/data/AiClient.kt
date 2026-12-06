package com.darsh.expensetracker.feature.ai.data

import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.feature.ai.domain.AiFailure
import com.darsh.expensetracker.feature.ai.domain.AiResult
import com.darsh.expensetracker.feature.ai.domain.AiTurn
import com.darsh.expensetracker.feature.sync.data.AuthRepository
import com.darsh.expensetracker.feature.sync.data.HttpTransport
import com.darsh.expensetracker.feature.sync.data.OfflineException
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject

/** Where the AI client gets a sign-in from. The real one is [AuthRepository]; tests use a fake. */
interface AccessTokens {
    /** A working access token, null when signed out. Throws [OfflineException] when the cloud can't be reached. */
    suspend fun get(): String?

    /** A fresh token after the cloud refused the last one. */
    suspend fun renew(): String? = null
}

/** A fixed token, for tests and previews. */
fun AccessTokens(token: suspend () -> String?): AccessTokens = object : AccessTokens {
    override suspend fun get(): String? = token()
}

/**
 * Talks to the AI cloud function (spec 8.1). The app never talks to an AI directly and never holds an AI key.
 * Every failure becomes an [AiFailure] with a friendly message (spec 8.6); nothing here throws.
 */
class AiClient(
    private val config: CloudConfig,
    private val http: HttpTransport,
    private val tokens: AccessTokens,
) {
    @Inject constructor(config: CloudConfig, http: HttpTransport, auth: AuthRepository) :
        this(
            config, http,
            object : AccessTokens {
                override suspend fun get() = auth.accessToken()
                override suspend fun renew() = auth.renewAccessToken()
            },
        )

    /** A review of the period in [summary]. [monthly] is true for the automatic one on the 1st (spec 8.3). */
    suspend fun report(summary: String, monthly: Boolean): AiResult =
        call(JSONObject().put("job", "report").put("kind", if (monthly) "MONTHLY" else "ON_DEMAND").put("summary", summary))

    /** An answer to [question], with the chat so far (only the last [MAX_HISTORY] go). */
    suspend fun chat(summary: String, question: String, history: List<AiTurn>): AiResult {
        val turns = JSONArray()
        history.takeLast(MAX_HISTORY).forEach { t -> turns.put(JSONObject().put("role", if (t.fromUser) "USER" else "AI").put("content", t.text)) }
        return call(JSONObject().put("job", "chat").put("summary", summary).put("question", question).put("history", turns))
    }

    private suspend fun call(body: JSONObject): AiResult {
        if (!config.isSetUp) return AiResult.Failed(AiFailure.NOT_IN_BUILD)
        return try {
            val token = tokens.get() ?: return AiResult.Failed(AiFailure.NOT_SIGNED_IN)
            var res = send(token, body)
            // The sign-in ran out between checks: renew it quietly and try once more (spec 8.6).
            if (res.code == 401) {
                val fresh = tokens.renew() ?: return AiResult.Failed(AiFailure.NOT_SIGNED_IN)
                res = send(fresh, body)
            }
            val json = runCatching { JSONObject(res.body) }.getOrNull()
            val text = json?.optString("text").orEmpty()
            if (res.ok && text.isNotBlank()) AiResult.Answer(text.trim(), json?.optString("model").orEmpty())
            else AiResult.Failed(AiFailure.fromCloud(res.code, json?.optString("error")?.ifBlank { null }))
        } catch (e: OfflineException) {
            AiResult.Failed(AiFailure.OFFLINE)
        }
    }

    private suspend fun send(token: String, body: JSONObject) = http.send(
        "POST",
        config.supabaseUrl.trimEnd('/') + "/functions/v1/" + config.aiFunction,
        mapOf("apikey" to config.supabasePublishableKey, "Authorization" to "Bearer $token"),
        body.toString(),
    )

    companion object {
        const val MAX_HISTORY = 6
    }
}
