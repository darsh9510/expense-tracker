package com.darsh.expensetracker.feature.ai.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.feature.ai.domain.AiFailure
import com.darsh.expensetracker.feature.ai.domain.AiResult
import com.darsh.expensetracker.feature.ai.domain.AiTurn
import com.darsh.expensetracker.feature.sync.data.HttpResponse
import com.darsh.expensetracker.feature.sync.data.HttpTransport
import com.darsh.expensetracker.feature.sync.data.OfflineException
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.IOException

/** Specs 8.1 and 8.6 from the app's side, with a pretend cloud. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class AiClientTest {
    private val config = CloudConfig("https://abc.supabase.co/", "sb_publishable_x", "web", aiFunction = "ai-test")

    private class FakeCloud(var answer: () -> HttpResponse) : HttpTransport {
        val calls = mutableListOf<Triple<String, Map<String, String>, String?>>()
        override suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse {
            calls += Triple(url, headers, body)
            return answer()
        }
    }

    private fun client(cloud: FakeCloud, token: String? = "tok", cfg: CloudConfig = config) = AiClient(cfg, cloud, AccessTokens { token })

    @Test fun sendsTheSummaryToTheFunctionWithTheSignIn() = runTest {
        val cloud = FakeCloud { HttpResponse(200, """{"text":" Hello ","model":"Groq (openai/gpt-oss-120b)"}""") }
        val result = client(cloud).report("SUMMARY", monthly = true)
        assertEquals(AiResult.Answer("Hello", "Groq (openai/gpt-oss-120b)"), result)
        val (url, headers, body) = cloud.calls.single()
        assertEquals("https://abc.supabase.co/functions/v1/ai-test", url)
        assertEquals("Bearer tok", headers["Authorization"])
        assertEquals("sb_publishable_x", headers["apikey"])
        val json = JSONObject(body!!)
        assertEquals("report", json.getString("job"))
        assertEquals("MONTHLY", json.getString("kind"))
        assertEquals("SUMMARY", json.getString("summary"))
    }

    @Test fun chatSendsOnlyTheLast6Messages() = runTest {
        val cloud = FakeCloud { HttpResponse(200, """{"text":"₹500","model":"m"}""") }
        val history = (1..10).map { AiTurn(it % 2 == 1, "m$it") }
        client(cloud).chat("S", "How much?", history)
        val json = JSONObject(cloud.calls.single().third!!)
        val turns = json.getJSONArray("history")
        assertEquals(6, turns.length())
        assertEquals("m5", turns.getJSONObject(0).getString("content"))
        assertEquals("USER", turns.getJSONObject(0).getString("role"))
        assertEquals("How much?", json.getString("question"))
    }

    @Test fun eachSituationHasItsMessage() = runTest {
        suspend fun failure(code: Int, body: String) = (client(FakeCloud { HttpResponse(code, body) }).report("S", false) as AiResult.Failed).failure
        assertEquals(AiFailure.LIMIT, failure(429, """{"error":"limit"}"""))
        assertEquals(AiFailure.FAILED, failure(502, """{"error":"failed"}"""))
        assertEquals(AiFailure.NOT_SET_UP, failure(503, """{"error":"not_set_up"}"""))
        assertEquals(AiFailure.NOT_SIGNED_IN, failure(401, """{"error":"not_signed_in"}"""))
        assertEquals(AiFailure.NOT_SET_UP, failure(404, "Function not found"))
        assertEquals(AiFailure.FAILED, failure(200, "{}"))
    }

    @Test fun offlineSignedOutAndNoCloudInTheBuild() = runTest {
        val cloud = FakeCloud { throw OfflineException(IOException("no network")) }
        assertEquals(AiResult.Failed(AiFailure.OFFLINE), client(cloud).report("S", false))
        assertEquals(AiResult.Failed(AiFailure.NOT_SIGNED_IN), client(FakeCloud { error("not called") }, token = null).report("S", false))
        val noCloud = CloudConfig("", "", "")
        val untouched = FakeCloud { error("not called") }
        assertEquals(AiResult.Failed(AiFailure.NOT_IN_BUILD), client(untouched, cfg = noCloud).report("S", false))
        assertTrue(untouched.calls.isEmpty())
    }

    @Test fun offlineWhileRenewingTheSignIn() = runTest {
        val c = AiClient(config, FakeCloud { error("not called") }, AccessTokens { throw OfflineException(IOException("x")) })
        assertEquals(AiResult.Failed(AiFailure.OFFLINE), c.chat("S", "q", emptyList()))
    }

    @Test fun anExpiredSignInIsRenewedQuietlyOnce() = runTest {
        var calls = 0
        val cloud = FakeCloud { calls++; if (calls == 1) HttpResponse(401, "{\"error\":\"not_signed_in\"}") else HttpResponse(200, "{\"text\":\"ok\",\"model\":\"m\"}") }
        val tokens = object : AccessTokens {
            override suspend fun get() = "old"
            override suspend fun renew() = "new"
        }
        assertEquals(AiResult.Answer("ok", "m"), AiClient(config, cloud, tokens).report("S", false))
        assertEquals(listOf("Bearer old", "Bearer new"), cloud.calls.map { it.second["Authorization"] })
    }

    @Test fun whenRenewingFailsItAsksToSignIn() = runTest {
        val cloud = FakeCloud { HttpResponse(401, "{\"error\":\"not_signed_in\"}") }
        val tokens = object : AccessTokens {
            override suspend fun get() = "old"
            override suspend fun renew(): String? = null
        }
        assertEquals(AiResult.Failed(AiFailure.NOT_SIGNED_IN), AiClient(config, cloud, tokens).report("S", false))
        assertEquals(1, cloud.calls.size)
    }

    @Test fun everyMessageIsFriendly() {
        AiFailure.entries.forEach { assertTrue(it.message.endsWith(".")) }
        assertEquals("You're offline. Try again when you're connected.", AiFailure.OFFLINE.message)
    }
}
