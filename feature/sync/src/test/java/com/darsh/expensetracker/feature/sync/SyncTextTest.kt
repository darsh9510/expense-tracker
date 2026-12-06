package com.darsh.expensetracker.feature.sync

import com.darsh.expensetracker.feature.sync.domain.SyncText
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Spec 7.7 wording. */
class SyncTextTest {
    private val india = ZoneId.of("Asia/Kolkata")
    private fun at(day: Int, hour: Int, minute: Int) = LocalDateTime.of(2026, 12, day, hour, minute).atZone(india).toInstant().toEpochMilli()

    @Test fun lastSyncedTime() {
        val now = at(6, 10, 0)
        assertEquals("Last synced today 9:14 AM", SyncText.lastSynced(at(6, 9, 14), now, india))
        assertEquals("Last synced yesterday 8:05 PM", SyncText.lastSynced(at(5, 20, 5), now, india))
        assertEquals("Last synced 3 Dec, 9:14 AM", SyncText.lastSynced(at(3, 9, 14), now, india))
        assertEquals("Not synced yet", SyncText.lastSynced(0, now, india))
    }

    @Test fun waitingCount() {
        assertEquals("Everything is backed up", SyncText.waiting(0))
        assertEquals("1 change waiting to upload", SyncText.waiting(1))
        assertEquals("3 changes waiting to upload", SyncText.waiting(3))
        assertEquals("1,50,000 changes waiting to upload", SyncText.waiting(150_000))
    }

    @Test fun progressLine() {
        assertEquals("Uploading 1,240 of 3,500", SyncText.progress(1_240, 3_500, 0, null))
        assertEquals("Downloading 2,000 of 3,500", SyncText.progress(0, 0, 2_000, 3_500))
        assertEquals("Syncing…", SyncText.progress(0, 0, 0, null))
    }

    @Test fun eachFailureSaysWhatHappensNext() {
        assertEquals("You're offline. It will sync once you're connected.", SyncText.retry("You're offline"))
        assertEquals("Signed out: sign in again to keep syncing.", SyncText.retry("Signed out: sign in again"))
        assertEquals("Couldn't reach the cloud. Will try again in a few minutes.", SyncText.retry("Couldn't reach the cloud. Will try again"))
        assertEquals("", SyncText.retry(""))
    }
}
