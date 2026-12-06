package com.darsh.expensetracker.feature.sync

import com.darsh.expensetracker.feature.sync.data.HttpResponse
import com.darsh.expensetracker.feature.sync.data.HttpTransport
import com.darsh.expensetracker.feature.sync.data.OfflineException
import java.io.IOException

/** A pretend Supabase for tests: answers each request with the next queued reply, and records what was asked. */
class FakeCloud : HttpTransport {
    data class Request(val method: String, val url: String, val headers: Map<String, String>, val body: String?)

    val requests = mutableListOf<Request>()
    var offline = false
    var handler: (Request) -> HttpResponse = { HttpResponse(404, "{}") }

    override suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse {
        val r = Request(method, url, headers, body)
        requests += r
        if (offline) throw OfflineException(IOException("no internet"))
        return handler(r)
    }

    companion object {
        fun session(userId: String, email: String, access: String = "access-$userId", refresh: String = "refresh-$userId", expiresIn: Long = 3600) =
            HttpResponse(200, """{"access_token":"$access","refresh_token":"$refresh","expires_in":$expiresIn,"user":{"id":"$userId","email":"$email"}}""")
    }
}
