package com.darsh.expensetracker.feature.sync.data

import com.darsh.expensetracker.core.common.CloudConfig
import org.json.JSONArray
import java.net.URLEncoder
import javax.inject.Inject

/** Supabase's table service (PostgREST), over plain HTTPS (spec 7.4, D-24). */
class CloudRest @Inject constructor(
    private val config: CloudConfig,
    private val http: HttpTransport,
) {
    private val base get() = config.supabaseUrl.trimEnd('/') + "/rest/v1"
    private fun headers(token: String, prefer: String? = null) = buildMap {
        put("apikey", config.supabasePublishableKey)
        put("Authorization", "Bearer $token")
        if (prefer != null) put("Prefer", prefer)
    }

    private fun check(r: HttpResponse): HttpResponse {
        if (!r.ok) throw CloudRefusedException(r.code, "the cloud answered ${r.code}: ${r.body.take(200)}")
        return r
    }

    /** Adds or replaces rows. The cloud keeps its own copy where it is newer (keep_newest). */
    suspend fun upsert(table: String, rows: JSONArray, token: String) {
        check(http.send("POST", "$base/$table?on_conflict=user_id,id", headers(token, "resolution=merge-duplicates,return=minimal"), rows.toString()))
    }

    /** Deletes rows for good. Row Level Security limits it to your own rows. */
    suspend fun delete(table: String, ids: List<String>, token: String) {
        val list = ids.joinToString(",") { "\"" + it.replace("\"", "") + "\"" }
        check(http.send("DELETE", "$base/$table?id=in.${enc("($list)")}", headers(token, "return=minimal")))
    }

    /** One page of rows the cloud saved after [since] (its own clock), oldest first. */
    suspend fun changedSince(table: String, since: Long, offset: Int, limit: Int, token: String): JSONArray {
        val url = "$base/$table?select=*&server_updated_at=gt.$since&order=server_updated_at.asc,id.asc&limit=$limit&offset=$offset"
        return JSONArray(check(http.send("GET", url, headers(token))).body.ifBlank { "[]" })
    }

    /** How many rows the cloud has in [table] for you, from the `content-range` answer ("0-0/3500"). */
    suspend fun count(table: String, token: String): Int {
        val r = check(http.send("GET", "$base/$table?select=id&limit=1", headers(token, "count=exact")))
        return r.headers["content-range"]?.substringAfter("/")?.toIntOrNull() ?: 0
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
