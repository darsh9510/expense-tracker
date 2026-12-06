package com.darsh.expensetracker.feature.sync

import com.darsh.expensetracker.feature.sync.domain.SignInResult
import com.darsh.expensetracker.feature.sync.domain.SignInRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sign-in rules of spec 7.2 that need no phone. */
class SignInRulesTest {
    @Test fun nonceIsSha256Hex() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", SignInRules.hashNonce("abc"))
    }

    @Test fun renewsAMinuteBeforeExpiry() {
        assertFalse(SignInRules.needsRefresh(expiresAtMs = 200_000, nowMs = 100_000))
        assertTrue(SignInRules.needsRefresh(expiresAtMs = 150_000, nowMs = 100_000))
        assertTrue(SignInRules.needsRefresh(expiresAtMs = 0, nowMs = 100_000))
    }

    @Test fun onlyTheDataOwnerMaySignIn() {
        assertTrue(SignInRules.mayUse(dataOwnerId = "", accountId = "a"))
        assertTrue(SignInRules.mayUse(dataOwnerId = "a", accountId = "a"))
        assertFalse(SignInRules.mayUse(dataOwnerId = "a", accountId = "b"))
    }

    @Test fun messages() {
        assertNull(SignInRules.message(SignInResult.Cancelled))
        assertEquals("You're offline. Try again when connected.", SignInRules.message(SignInResult.Offline))
        assertEquals("This phone's data belongs to another account. Sign in with that one.", SignInRules.message(SignInResult.WrongAccount))
    }
}
