package com.darsh.expensetracker.feature.sync

import com.darsh.expensetracker.feature.sync.domain.LocalRow
import com.darsh.expensetracker.feature.sync.domain.SyncResult
import com.darsh.expensetracker.feature.sync.domain.SyncRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sync rules of spec 7.4 that need no phone. */
class SyncRulesTest {
    @Test fun aNewerDownloadWins() {
        assertTrue(SyncRules.takeDownloaded(null, remoteUpdatedAt = 5, deletedHere = false))
        assertTrue(SyncRules.takeDownloaded(LocalRow(updatedAt = 4, pending = true), 5, false))
        assertTrue(SyncRules.takeDownloaded(LocalRow(updatedAt = 4, pending = false), 5, false))
    }

    @Test fun anOlderOrSameDownloadChangesNothing() {
        assertFalse(SyncRules.takeDownloaded(LocalRow(updatedAt = 6, pending = true), 5, false))
        assertFalse(SyncRules.takeDownloaded(LocalRow(updatedAt = 5, pending = false), 5, false))
        assertFalse(SyncRules.takeDownloaded(LocalRow(updatedAt = 5, pending = true), 5, false))
    }

    @Test fun aRowDeletedForGoodStaysDeleted() {
        assertFalse(SyncRules.takeDownloaded(null, 5, deletedHere = true))
    }

    @Test fun downloadsLookAMinuteBack() {
        assertEquals(0L, SyncRules.downloadSince(0))
        assertEquals(40_000L, SyncRules.downloadSince(100_000))
    }

    @Test fun failureReasons() {
        assertEquals("You're offline", SyncRules.errorText(SyncResult.Offline))
        assertEquals("Signed out: sign in again", SyncRules.errorText(SyncResult.SignedOut))
        assertEquals("Couldn't sync (the cloud answered 404: no table). Will try again", SyncRules.errorText(SyncResult.Failed("the cloud answered 404: no table")))
        assertEquals("", SyncRules.errorText(SyncResult.Done(1, 2)))
    }
}
