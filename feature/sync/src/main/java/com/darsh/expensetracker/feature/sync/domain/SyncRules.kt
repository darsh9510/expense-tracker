package com.darsh.expensetracker.feature.sync.domain

/** A row as the phone has it, for deciding whether a downloaded copy replaces it. */
data class LocalRow(val updatedAt: Long, val pending: Boolean)

/** How a sync run ended (spec 7.4). */
sealed interface SyncResult {
    data class Done(val uploaded: Int, val downloaded: Int) : SyncResult
    data object Offline : SyncResult
    data object SignedOut : SyncResult
    data object NotSetUp : SyncResult
    data class Failed(val reason: String) : SyncResult
}

/** How a restore from the cloud ended (spec 7.6). */
sealed interface RestoreResult {
    data object NothingToRestore : RestoreResult
    data class Finished(val sync: SyncResult) : RestoreResult
}

/** The sync rules of spec 7.4. Pure, so they are tested without a phone. */
object SyncRules {
    /** Rows go up in batches of this many. */
    const val UPLOAD_BATCH = 500

    /** Rows come down in pages of this many. */
    const val DOWNLOAD_PAGE = 1000

    /**
     * Downloads look a minute further back than the last one, in case a save in the cloud finished
     * just after the last download started. Seeing a row twice changes nothing.
     */
    const val DOWNLOAD_OVERLAP_MS = 60_000L

    fun downloadSince(lastPulledAt: Long): Long = (lastPulledAt - DOWNLOAD_OVERLAP_MS).coerceAtLeast(0)

    /**
     * Last edit wins (D-03): a downloaded row replaces the phone's copy only when it is a newer edit.
     * The same edit (such as the phone's own upload coming back) changes nothing.
     * A row deleted for good on the phone stays deleted.
     */
    fun takeDownloaded(local: LocalRow?, remoteUpdatedAt: Long, deletedHere: Boolean): Boolean = when {
        deletedHere -> false
        local == null -> true
        else -> remoteUpdatedAt > local.updatedAt
    }

    /** The short reason shown in Settings when a sync didn't finish (spec 7.7). Blank when it worked. */
    fun errorText(result: SyncResult): String = when (result) {
        is SyncResult.Done, SyncResult.NotSetUp -> ""
        SyncResult.Offline -> "You're offline"
        SyncResult.SignedOut -> "Signed out: sign in again"
        // The reason (for example "the cloud answered 404: ...") is shown so a problem can be found from a screenshot.
        is SyncResult.Failed -> "Couldn't sync (${result.reason}). Will try again"
    }
}
