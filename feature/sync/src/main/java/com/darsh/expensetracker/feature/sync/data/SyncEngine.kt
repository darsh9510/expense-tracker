package com.darsh.expensetracker.feature.sync.data

import com.darsh.expensetracker.core.common.StartupTimes
import com.darsh.expensetracker.core.common.CloudConfig
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.core.database.sync.CloudTables
import com.darsh.expensetracker.feature.sync.domain.RestoreResult
import com.darsh.expensetracker.feature.sync.domain.SyncResult
import com.darsh.expensetracker.feature.sync.domain.SyncRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

/** Progress of a running sync, for Settings (spec 7.7). */
data class SyncProgress(val uploaded: Int, val downloaded: Int, val toUpload: Int, val toDownload: Int? = null)

/**
 * Keeps the phone and the cloud in step (spec 7.4). One run: deletions go up, then pending rows go up,
 * then rows the cloud changed since last time come down, table by table. Last edit wins.
 * Every step is safe to repeat, so an interrupted run just carries on next time.
 */
@Singleton
class SyncEngine @Inject constructor(
    private val config: CloudConfig,
    private val auth: AuthRepository,
    private val local: LocalTables,
    private val cloud: CloudRest,
    private val settings: SettingsStore,
    /** Writes the shared copy for a partner after each sync (spec 19.2). */
    private val partner: PartnerPublisher = PartnerPublisher.None,
) {
    private val lock = Mutex()
    private val _progress = MutableStateFlow<SyncProgress?>(null)

    /** Null when no sync is running. */
    val progress: StateFlow<SyncProgress?> = _progress.asStateFlow()

    suspend fun run(now: () -> Long = System::currentTimeMillis): SyncResult = lock.withLock {
        StartupTimes.mark("Sync: started")
        val result = try {
            withContext(Dispatchers.IO) { runLocked(now) }
        } catch (e: OfflineException) {
            SyncResult.Offline
        } catch (e: CloudRefusedException) {
            if (e.code == 401) SyncResult.SignedOut else SyncResult.Failed(e.message ?: "refused")
        } catch (e: org.json.JSONException) {
            SyncResult.Failed("the cloud's answer didn't make sense")
        } finally {
            _progress.value = null
        }
        if (result !is SyncResult.NotSetUp) {
            if (result is SyncResult.Done) settings.set(Key.SyncLastOkAt, now().toString())
            // Partner mode (spec 19.2): a failure here never fails the sync; the next sync tries again.
            if (result is SyncResult.Done) try { partner.publish() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
            settings.set(Key.SyncLastError, SyncRules.errorText(result))
        }
        StartupTimes.mark("Sync: finished")
        result
    }

    private suspend fun runLocked(now: () -> Long): SyncResult {
        if (!config.isSetUp) return SyncResult.NotSetUp
        if (!auth.isSignedIn()) return SyncResult.SignedOut
        var token = auth.accessToken() ?: return SyncResult.SignedOut
        val userId = auth.userId()
        local.claim(userId)
        var uploaded = 0
        var downloaded = 0
        _progress.value = SyncProgress(0, 0, local.pendingCount())

        // 1. Deletions first, so a deleted row can't come back down.
        for ((table, ids) in local.tombstones()) {
            ids.chunked(100).forEach { chunk ->
                cloud.delete(table, chunk, token)
                local.clearTombstones(table, chunk)
                uploaded += chunk.size
            }
        }

        // 2. Changes up.
        for (table in CloudTables.SYNC_ORDER) {
            var lastId = ""
            var sent = false
            while (true) {
                val rows = local.pending(table, userId, SyncRules.UPLOAD_BATCH, lastId)
                if (rows.isEmpty()) break
                token = auth.accessToken() ?: return SyncResult.SignedOut
                cloud.upsert(table, JSONArray(rows.map { it.json }), token)
                local.markUploaded(table, rows)
                lastId = rows.last().id
                sent = true
                uploaded += rows.size
                _progress.value = _progress.value?.copy(uploaded = uploaded)
            }
            if (sent) local.setLastPushedAt(table, now())
        }

        // 3. Changes down, by the cloud's own clock. The first time, count them for the progress line (spec 7.6).
        if (local.neverDownloaded()) {
            val total = CloudTables.SYNC_ORDER.sumOf { t -> cloud.count(t, auth.accessToken() ?: return SyncResult.SignedOut) }
            _progress.value = _progress.value?.copy(toDownload = total)
        }
        for (table in CloudTables.SYNC_ORDER) {
            val since = SyncRules.downloadSince(local.lastPulledAt(table))
            var newest = local.lastPulledAt(table)
            var offset = 0
            while (true) {
                token = auth.accessToken() ?: return SyncResult.SignedOut
                val page = cloud.changedSince(table, since, offset, SyncRules.DOWNLOAD_PAGE, token)
                if (page.length() == 0) break
                downloaded += local.applyDownloaded(table, page) { row, remote, deleted -> SyncRules.takeDownloaded(row, remote, deleted) }
                for (i in 0 until page.length()) newest = maxOf(newest, page.getJSONObject(i).getLong(CloudTables.SERVER_UPDATED_AT))
                _progress.value = _progress.value?.copy(downloaded = downloaded)
                if (page.length() < SyncRules.DOWNLOAD_PAGE) break
                offset += page.length()
            }
            local.setLastPulledAt(table, newest)
        }
        return SyncResult.Done(uploaded, downloaded)
    }

    /**
     * Brings everything back from the cloud onto a fresh install (spec 7.6): clears what the app made by itself,
     * then downloads every row. If the cloud has nothing yet, the phone is left as it is.
     */
    suspend fun restore(now: () -> Long = System::currentTimeMillis): RestoreResult {
        val hasData = try {
            val token = auth.accessToken() ?: return RestoreResult.Finished(SyncResult.SignedOut)
            withContext(Dispatchers.IO) { cloud.count("accounts", token) + cloud.count("transactions", token) > 0 }
        } catch (e: OfflineException) {
            return RestoreResult.Finished(SyncResult.Offline)
        } catch (e: CloudRefusedException) {
            return RestoreResult.Finished(SyncResult.Failed(e.message ?: "refused"))
        }
        if (!hasData) return RestoreResult.NothingToRestore
        lock.withLock { withContext(Dispatchers.IO) { local.clearForRestore() } }
        return RestoreResult.Finished(run(now))
    }

    /** Whether you have entered anything on this phone (spec 7.6). */
    suspend fun phoneHasOwnData(): Boolean = withContext(Dispatchers.IO) { local.hasOwnData() }

    /** How many changes are waiting to go up (spec 7.7), again after every change. */
    fun observePendingCount() = local.observePendingCount()
}
