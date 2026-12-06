package com.darsh.expensetracker.feature.sync

import com.darsh.expensetracker.feature.sync.data.HttpResponse
import com.darsh.expensetracker.feature.sync.data.HttpTransport
import com.darsh.expensetracker.feature.sync.data.OfflineException
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLDecoder

/**
 * A pretend Supabase table service for tests. It behaves like supabase/migrations/0001_cloud_tables.sql:
 * rows keyed by (user_id, id), an older upload never replaces a newer row, and every save gets a
 * server_updated_at from the cloud's own clock.
 */
class FakeSupabase : HttpTransport {
    val tables = mutableMapOf<String, MutableMap<Pair<String, String>, JSONObject>>()
    private var clock = 1_000L
    var offline = false
    /** Goes offline after this many more downloads, to test an interrupted restore. */
    var downloadsBeforeOffline: Int? = null
    /** Goes offline after this many more uploads, to test an interrupted sync. */
    var uploadsBeforeOffline: Int? = null
    /** Runs during an upload, to change things on the phone while the request is "in flight". */
    var duringUpload: (() -> Unit)? = null

    fun rows(table: String): List<JSONObject> = tables[table].orEmpty().values.toList()
    fun row(table: String, id: String): JSONObject? = rows(table).firstOrNull { it.getString("id") == id }

    /** Saves a row as if another phone had uploaded it. */
    fun put(table: String, row: JSONObject) {
        val map = tables.getOrPut(table) { mutableMapOf() }
        val key = row.getString("user_id") to row.getString("id")
        val old = map[key]
        if (old != null && row.getLong("updated_at") < old.getLong("updated_at")) return
        map[key] = JSONObject(row.toString()).put("server_updated_at", ++clock)
    }

    override suspend fun send(method: String, url: String, headers: Map<String, String>, body: String?): HttpResponse {
        if (offline) throw OfflineException(IOException("no internet"))
        val path = url.substringAfter("/rest/v1/").substringBefore("?")
        val query = url.substringAfter("?", "").split("&").filter { it.isNotEmpty() }
            .associate { it.substringBefore("=") to URLDecoder.decode(it.substringAfter("="), "UTF-8") }
        return when (method) {
            "POST" -> {
                uploadsBeforeOffline?.let { left ->
                    if (left == 0) throw OfflineException(IOException("connection dropped"))
                    uploadsBeforeOffline = left - 1
                }
                duringUpload?.invoke()
                val rows = JSONArray(body)
                for (i in 0 until rows.length()) put(path, rows.getJSONObject(i))
                HttpResponse(201, "")
            }
            "GET" -> {
                if ("server_updated_at" !in query) {
                    // A count: "Prefer: count=exact" answers in the content-range header.
                    val n = rows(path).size
                    return HttpResponse(200, "[]", mapOf("content-range" to "0-0/$n"))
                }
                downloadsBeforeOffline?.let { left ->
                    if (left == 0) throw OfflineException(IOException("connection dropped"))
                    downloadsBeforeOffline = left - 1
                }
                val since = query.getValue("server_updated_at").removePrefix("gt.").toLong()
                val limit = query.getValue("limit").toInt()
                val offset = query.getValue("offset").toInt()
                val page = rows(path).filter { it.getLong("server_updated_at") > since }
                    .sortedWith(compareBy({ it.getLong("server_updated_at") }, { it.getString("id") }))
                    .drop(offset).take(limit)
                HttpResponse(200, JSONArray(page).toString())
            }
            "DELETE" -> {
                val ids = query.getValue("id").removePrefix("in.(").removeSuffix(")").split(",").map { it.trim('"') }.toSet()
                tables[path]?.keys?.removeAll { it.second in ids }
                HttpResponse(204, "")
            }
            else -> HttpResponse(405, "")
        }
    }
}
