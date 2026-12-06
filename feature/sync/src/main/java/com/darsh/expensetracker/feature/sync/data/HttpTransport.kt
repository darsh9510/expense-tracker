package com.darsh.expensetracker.feature.sync.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/** An answer from the cloud. */
data class HttpResponse(val code: Int, val body: String, val headers: Map<String, String> = emptyMap()) {
    val ok: Boolean get() = code in 200..299
}

/** No connection to the cloud: no internet, or it didn't answer. */
class OfflineException(cause: Throwable) : IOException(cause)

/** Sends one web request. Tests replace it with a fake cloud. */
interface HttpTransport {
    suspend fun send(method: String, url: String, headers: Map<String, String>, body: String? = null): HttpResponse
}

/** Android's own web client (no library, D-13 and D-24). */
class UrlTransport @Inject constructor() : HttpTransport {
    override suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse =
        withContext(Dispatchers.IO) {
            val conn = try {
                URL(url).openConnection() as HttpURLConnection
            } catch (e: IOException) {
                throw OfflineException(e)
            }
            try {
                conn.requestMethod = method
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
                if (body != null) {
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.outputStream.use { it.write(body.toByteArray()) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val responseHeaders = conn.headerFields.filterKeys { it != null }.mapKeys { it.key.lowercase() }.mapValues { it.value.joinToString(",") }
                HttpResponse(code, stream?.bufferedReader()?.use { it.readText() } ?: "", responseHeaders)
            } catch (e: IOException) {
                throw OfflineException(e)
            } finally {
                conn.disconnect()
            }
        }
}
