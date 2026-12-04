package com.darsh.expensetracker.core.common

/** When the app should ask for the fingerprint (spec specs/v0.1/1.8-fingerprint-lock.md). */
object AppLockPolicy {
    const val DEFAULT_TIMEOUT_MS: Long = 60_000L

    /**
     * @param enabled the lock switch in Settings.
     * @param deviceSecure whether the phone has a fingerprint or PIN set up. Without one, the app can't lock.
     * @param wentToBackgroundAt when the app was last left, or null if it is opening fresh.
     */
    fun shouldLock(enabled: Boolean, deviceSecure: Boolean, wentToBackgroundAt: Long?, now: Long, timeoutMs: Long): Boolean {
        if (!enabled || !deviceSecure) return false
        if (wentToBackgroundAt == null) return true
        val away = now - wentToBackgroundAt
        return away < 0 || away > timeoutMs // a clock change counts as "away too long"
    }
}
