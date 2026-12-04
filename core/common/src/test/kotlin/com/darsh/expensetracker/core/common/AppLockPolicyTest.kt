package com.darsh.expensetracker.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks from specs/v0.1/1.8-fingerprint-lock.md. */
class AppLockPolicyTest {
    private val minute = 60_000L

    @Test fun locksOnFirstOpen() =
        assertTrue(AppLockPolicy.shouldLock(enabled = true, deviceSecure = true, wentToBackgroundAt = null, now = 0, timeoutMs = minute))

    @Test fun doesNotLockAfterShortTrip() =
        assertFalse(AppLockPolicy.shouldLock(true, true, wentToBackgroundAt = 1_000, now = 1_000 + 59_000, timeoutMs = minute))

    @Test fun locksAfterMoreThanAMinute() =
        assertTrue(AppLockPolicy.shouldLock(true, true, wentToBackgroundAt = 1_000, now = 1_000 + 61_000, timeoutMs = minute))

    @Test fun neverLocksWhenTurnedOff() =
        assertFalse(AppLockPolicy.shouldLock(enabled = false, deviceSecure = true, wentToBackgroundAt = null, now = 0, timeoutMs = minute))

    @Test fun neverLocksWithoutPhoneSecurity() =
        assertFalse(AppLockPolicy.shouldLock(enabled = true, deviceSecure = false, wentToBackgroundAt = null, now = 0, timeoutMs = minute))

    @Test fun clockGoingBackwardsLocks() =
        assertTrue(AppLockPolicy.shouldLock(true, true, wentToBackgroundAt = 10_000, now = 5_000, timeoutMs = minute))
}
