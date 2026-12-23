package com.darsh.expensetracker.feature.sync.data

import android.content.Context
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.feature.sync.domain.PartnerLink
import com.darsh.expensetracker.feature.sync.domain.PartnerShares
import com.darsh.expensetracker.feature.sync.domain.PartnerSnapshot
import com.darsh.expensetracker.feature.sync.domain.PartnerText
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Builds your shared copy from your own data (spec 19.2). The app module provides it, since it reads every feature. */
interface PartnerSnapshotSource {
    suspend fun build(shares: PartnerShares, name: String, now: Long): PartnerSnapshot
}

/** Called after each sync to write your shared copy (spec 19.2). */
interface PartnerPublisher {
    suspend fun publish()

    /** For tests and builds without Partner mode. */
    object None : PartnerPublisher {
        override suspend fun publish() = Unit
    }
}

/** What happened when you asked the cloud for something in Partner mode. */
sealed interface PartnerResult<out T> {
    data class Done<T>(val value: T) : PartnerResult<T>
    data class Refused(val message: String) : PartnerResult<Nothing>
}

/** The partner's shared copy for their page (spec 19.3): fresh from the cloud, or the saved one when offline. */
data class PartnerView(val snapshot: PartnerSnapshot?, val offline: Boolean)

/**
 * Partner mode's cloud side (specs 19.1 to 19.3): links, the invite code, your shared copy and your partner's.
 * Everything goes through Supabase's table service; the partner tables are never synced into your own data.
 */
@Singleton
class PartnerRepository @Inject constructor(
    private val config: CloudConfig,
    private val auth: AuthRepository,
    private val http: HttpTransport,
    private val settings: SettingsStore,
    private val source: PartnerSnapshotSource,
    @ApplicationContext private val context: Context,
) : PartnerPublisher {
    private val base get() = config.supabaseUrl.trimEnd('/') + "/rest/v1"
    private val saved: File get() = File(context.filesDir, "partner_view.json")

    private fun headers(token: String, prefer: String? = null) = buildMap {
        put("apikey", config.supabasePublishableKey)
        put("Authorization", "Bearer $token")
        if (prefer != null) put("Prefer", prefer)
    }

    fun observeLink(): Flow<PartnerLink?> = settings.observeString(Key.PartnerLink).map { PartnerLink.decode(it) }

    /** Your pending invite code and when it runs out, if you made one. */
    fun observeInvite(): Flow<Pair<String, Long>?> = settings.observeString(Key.PartnerInvite).map { t ->
        t.split('|').takeIf { it.size == 2 }?.let { (c, e) -> e.toLongOrNull()?.let { c to it } }?.takeIf { it.second > System.currentTimeMillis() }
    }

    fun observeShares(): Flow<PartnerShares> = settings.observeString(Key.PartnerShares).map { PartnerShares.decode(it) }

    suspend fun setShares(shares: PartnerShares) = settings.set(Key.PartnerShares, shares.encode())

    /** The name your partner sees (spec 19.1): yours if set, else from your Google email. */
    suspend fun myName(): String = settings.getString(Key.PartnerMyName).trim().ifBlank { PartnerText.defaultName(settings.getString(Key.CloudEmail)) }

    fun observeMyName(): Flow<String> = settings.observeString(Key.PartnerMyName)

    suspend fun setMyName(name: String) = settings.set(Key.PartnerMyName, name.take(40))

    /** Runs one cloud call, turning offline and refusals into plain words. */
    private suspend fun <T> call(block: suspend (token: String) -> T): PartnerResult<T> = try {
        val token = auth.accessToken() ?: return PartnerResult.Refused(PartnerText.error("signed out"))
        PartnerResult.Done(withContext(Dispatchers.IO) { block(token) })
    } catch (e: OfflineException) {
        PartnerResult.Refused(PartnerText.OFFLINE)
    } catch (e: CloudRefusedException) {
        PartnerResult.Refused(PartnerText.error(e.message))
    } catch (e: org.json.JSONException) {
        PartnerResult.Refused(PartnerText.error(null))
    }

    private suspend fun send(method: String, path: String, token: String, body: String? = null, prefer: String? = null): String {
        val r = http.send(method, "$base/$path", headers(token, prefer), body)
        if (!r.ok) {
            val message = runCatching { JSONObject(r.body).optString("message").ifBlank { r.body } }.getOrDefault(r.body)
            throw CloudRefusedException(r.code, message.take(300))
        }
        return r.body
    }

    /** A new invite code (spec 19.1). */
    suspend fun invite(): PartnerResult<String> {
        val name = myName()
        val result = call { token ->
            JSONArray("[" + send("POST", "rpc/create_partner_code", token, JSONObject().put("my_name", name).toString()) + "]").getString(0)
        }
        if (result is PartnerResult.Done) settings.set(Key.PartnerInvite, result.value + "|" + (System.currentTimeMillis() + DAY_MS))
        return result
    }

    /** Links with the person who made [code]. Returns their name. */
    suspend fun link(code: String): PartnerResult<String> {
        val name = myName()
        val result = call { token ->
            JSONArray("[" + send("POST", "rpc/link_partner", token, JSONObject().put("the_code", code).put("my_name", name).toString()) + "]").getString(0)
        }
        if (result is PartnerResult.Done) refresh()
        return result
    }

    /** Stop sharing (spec 19.1): ends the link for both and deletes both shared copies. */
    suspend fun stop(): PartnerResult<Unit> {
        val result = call { token -> send("POST", "rpc/end_partner", token, "{}"); Unit }
        if (result is PartnerResult.Done) forget()
        return result
    }

    /** Reads who you're linked with from the cloud and keeps it on the phone. */
    suspend fun refresh(): PartnerResult<PartnerLink?> {
        val me = auth.userId()
        val result = call { token -> JSONArray(send("GET", "partners?select=*", token).ifBlank { "[]" }) }
        if (result !is PartnerResult.Done) return result as PartnerResult.Refused
        val rows = (0 until result.value.length()).map { result.value.getJSONObject(it) }
        fun JSONObject.text(k: String): String? = if (isNull(k)) null else optString(k)
        val active = rows.firstOrNull { it.text("partner_id") != null && it.text("ended_at") == null }
        val link = active?.let { r ->
            val iOwn = r.getString("owner_id") == me
            PartnerLink(
                partnerId = if (iOwn) r.getString("partner_id") else r.getString("owner_id"),
                partnerName = (if (iOwn) r.text("partner_name") else r.text("owner_name")) ?: "Your partner",
                linkedAt = r.optLong("linked_at"),
            )
        }
        settings.set(Key.PartnerLink, link?.encode().orEmpty())
        val invite = rows.firstOrNull { it.getString("owner_id") == me && it.text("partner_id") == null && it.optLong("code_expires_at") > System.currentTimeMillis() }
        settings.set(Key.PartnerInvite, invite?.let { it.getString("code") + "|" + it.getLong("code_expires_at") }.orEmpty())
        if (link == null) saved.delete()
        return PartnerResult.Done(link)
    }

    /** Writes your shared copy, or deletes it when nothing is ticked (spec 19.2). Quietly does nothing offline. */
    override suspend fun publish() {
        if (!config.isSetUp || !auth.isSignedIn()) return
        if (refresh() !is PartnerResult.Done) return
        if (PartnerLink.decode(settings.getString(Key.PartnerLink)) == null) return
        val shares = PartnerShares.decode(settings.getString(Key.PartnerShares))
        val me = auth.userId()
        if (shares.isEmpty) {
            call { token -> send("DELETE", "partner_snapshots?owner_id=eq.$me", token, prefer = "return=minimal") }
            return
        }
        val now = System.currentTimeMillis()
        val body = PartnerJson.write(source.build(shares, myName(), now))
        call { token ->
            val row = JSONObject().put("owner_id", me).put("body", body).put("updated_at", now)
            send("POST", "partner_snapshots?on_conflict=owner_id", token, JSONArray().put(row).toString(), "resolution=merge-duplicates,return=minimal")
        }
    }

    /** Your partner's shared copy (spec 19.3). Offline, the last one saved, with [PartnerView.offline] set. */
    suspend fun partnerView(): PartnerView {
        val link = PartnerLink.decode(settings.getString(Key.PartnerLink)) ?: return PartnerView(null, false)
        val result = call { token -> JSONArray(send("GET", "partner_snapshots?select=body&owner_id=eq.${link.partnerId}", token).ifBlank { "[]" }) }
        return when (result) {
            is PartnerResult.Done -> {
                val body = if (result.value.length() == 0) null else result.value.getJSONObject(0).getString("body")
                withContext(Dispatchers.IO) { if (body == null) saved.delete() else saved.writeText(body) }
                PartnerView(body?.let { runCatching { PartnerJson.read(it) }.getOrNull() }, false)
            }
            is PartnerResult.Refused -> PartnerView(savedView(), true)
        }
    }

    /** The last copy kept on this phone, if any. */
    suspend fun savedView(): PartnerSnapshot? = withContext(Dispatchers.IO) {
        if (!saved.exists()) null else runCatching { PartnerJson.read(saved.readText()) }.getOrNull()
    }

    private suspend fun forget() {
        settings.set(Key.PartnerLink, "")
        settings.set(Key.PartnerInvite, "")
        withContext(Dispatchers.IO) { saved.delete() }
    }

    private companion object {
        const val DAY_MS = 86_400_000L
    }
}
