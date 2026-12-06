package com.darsh.expensetracker

import com.darsh.expensetracker.core.database.SettingsStore
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Spec 7.8: the fingerprint lock is gone. The app opens straight to Home and Settings has no lock switch. */
class NoAppLockTest {
    private val sources = File("src/main").walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.toList()

    @Test fun noFingerprintPromptOrLockScreen() {
        val offenders = sources.filter { f -> f.readText().let { "BiometricPrompt" in it || "LockedScreen" in it } }
        assertTrue("Still asks for a fingerprint: $offenders", offenders.isEmpty())
    }

    @Test fun settingsHasNoLockSwitch() {
        val settings = File("src/main/java/com/darsh/expensetracker/ui/SettingsScreen.kt").readText()
        assertFalse("Fingerprint lock" in settings)
    }

    @Test fun theLockSettingIsNoLongerRead() {
        assertTrue(SettingsStore.Key.entries.none { it.key.startsWith("app_lock") })
    }

    @Test fun theFingerprintLibraryIsRemoved() {
        assertFalse("biometric" in File("build.gradle.kts").readText())
    }
}
