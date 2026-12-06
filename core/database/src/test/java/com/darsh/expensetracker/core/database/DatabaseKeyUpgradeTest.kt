package com.darsh.expensetracker.core.database

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Issue 76: the database opens with a direct key, and an old database moves over once without losing anything. */
class DatabaseKeyUpgradeTest {
    private val password = ByteArray(32) { it.toByte() }
    private val raw = DatabaseKeyUpgrade.rawKey(password)

    /** Pretend files: each name holds (key it's locked with, rows). */
    private class FakeFiles : DatabaseKeyUpgrade.Files {
        val files = mutableMapOf<String, Pair<String, Int>>()
        var failCopy = false
        var stopAfterRenames: Int? = null
        var renames = 0
        override fun exists(name: String) = name in files
        override fun rename(from: String, to: String) {
            if (stopAfterRenames == renames) { stopAfterRenames = null; throw IllegalStateException("phone died") }
            files.remove(to)
            files[to] = files.remove(from) ?: return
            renames++
        }
        override fun delete(name: String) { files.remove(name) }
        override fun opens(name: String, key: ByteArray) = files[name]?.first == String(key)
        override fun copy(from: String, fromKey: ByteArray, to: String, toKey: ByteArray) {
            check(opens(from, fromKey))
            if (failCopy) throw IllegalStateException("disk full")
            files[to] = String(toKey) to files.getValue(from).second
        }
        override fun same(a: String, aKey: ByteArray, b: String, bKey: ByteArray) =
            opens(a, aKey) && opens(b, bKey) && files.getValue(a).second == files.getValue(b).second
    }

    @Test fun theKeyIsDirectSoItIsNotStretched() {
        val text = String(raw)
        assertTrue(text.startsWith("x'") && text.endsWith("'"))
        assertEquals(67, raw.size)
        assertEquals("x'000102030405060708090A0B0C0D0E0F101112131415161718191A1B1C1D1E1F'", text)
    }

    @Test fun aFreshInstallUsesTheDirectKey() {
        val files = FakeFiles()
        assertArrayEquals(raw, DatabaseKeyUpgrade(files).keyFor("db", password))
    }

    @Test fun anOldDatabaseMovesOverOnceWithEveryRow() {
        val files = FakeFiles().apply { files["db"] = String(password) to 1_200 }
        assertArrayEquals(raw, DatabaseKeyUpgrade(files).keyFor("db", password))
        assertEquals(mapOf("db" to (String(raw) to 1_200)), files.files)
        // The next start doesn't copy again.
        files.failCopy = true
        assertArrayEquals(raw, DatabaseKeyUpgrade(files).keyFor("db", password))
    }

    @Test fun ifTheCopyFailsTheAppKeepsWorkingAsBefore() {
        val files = FakeFiles().apply { files["db"] = String(password) to 50; failCopy = true }
        assertArrayEquals(password, DatabaseKeyUpgrade(files).keyFor("db", password))
        assertEquals(mapOf("db" to (String(password) to 50)), files.files)
    }

    @Test fun ifThePhoneDiesHalfWayNothingIsLost() {
        // A rename fails after the old file is set aside: it is put back, and the app keeps working.
        val files = FakeFiles().apply { files["db"] = String(password) to 50; stopAfterRenames = 1 }
        assertArrayEquals(password, DatabaseKeyUpgrade(files).keyFor("db", password))
        assertEquals(String(password) to 50, files.files["db"])
        // Simulate a crash that left the old file set aside and no database.
        files.files.clear(); files.files["db-old"] = String(password) to 50; files.files["db-directkey"] = String(raw) to 50
        files.stopAfterRenames = null
        assertArrayEquals(raw, DatabaseKeyUpgrade(files).keyFor("db", password))
        assertEquals(mapOf("db" to (String(raw) to 50)), files.files)
        assertFalse(files.exists("db-old"))
    }
}
