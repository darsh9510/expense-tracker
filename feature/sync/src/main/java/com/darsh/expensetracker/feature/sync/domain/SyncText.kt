package com.darsh.expensetracker.feature.sync.domain

import com.darsh.expensetracker.core.common.ClockStyle
import com.darsh.expensetracker.core.common.Money
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Wording for sync status and progress (specs 7.5 to 7.7). Pure, so it is tested without a phone. */
object SyncText {
    private val TIME: DateTimeFormatter get() = ClockStyle.formatter()
    private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    /** 3500 → "3,500", 150000 → "1,50,000" (Indian grouping, like money in the app). */
    fun count(n: Int): String = Money.groupIndian(n.toLong())

    /** "Last synced today 9:14 AM", "Last synced yesterday 8:05 PM", "Last synced 3 Dec, 9:14 AM" or "Not synced yet". */
    fun lastSynced(lastOkAt: Long, now: Long, zone: ZoneId): String {
        if (lastOkAt <= 0) return "Not synced yet"
        val at = Instant.ofEpochMilli(lastOkAt).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val time = at.format(TIME)
        return "Last synced " + when (at.toLocalDate()) {
            today -> "today $time"
            today.minusDays(1) -> "yesterday $time"
            else -> at.format(DAY) + ", " + time
        }
    }

    /** "Everything is backed up", "1 change waiting to upload", "3 changes waiting to upload". */
    fun waiting(n: Int): String = when (n) {
        0 -> "Everything is backed up"
        1 -> "1 change waiting to upload"
        else -> count(n) + " changes waiting to upload"
    }

    /** The progress line while syncing: "Uploading 1,240 of 3,500", "Downloading 2,000 of 3,500" or "Syncing…". */
    fun progress(uploaded: Int, toUpload: Int, downloaded: Int, toDownload: Int?): String = when {
        toDownload != null && toDownload > 0 && downloaded > 0 -> "Downloading ${count(downloaded)} of ${count(toDownload)}"
        toUpload > 0 && uploaded < toUpload -> "Uploading ${count(uploaded)} of ${count(toUpload)}"
        else -> "Syncing…"
    }

    /** What happens next after a failed sync. */
    fun retry(error: String): String = when (error) {
        "" -> ""
        "You're offline" -> "You're offline. It will sync once you're connected."
        "Signed out: sign in again" -> "Signed out: sign in again to keep syncing."
        else -> "$error in a few minutes."
    }
}
