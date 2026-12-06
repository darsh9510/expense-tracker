package com.darsh.expensetracker.core.database

/**
 * Opens the database with a direct key instead of a stretched password (issue 76).
 *
 * Until v0.7 the database was locked with a 32-byte random password, which SQLCipher stretches with
 * 256,000 rounds of hashing every time a connection opens. The password is already random, so the
 * stretching only made the app slow to start. The same 32 bytes are now used directly as the key
 * (SQLCipher's `x'…'` form), and an existing database is copied over to the direct key once.
 *
 * Safe if the phone dies half way: the old file is only set aside once the new copy has been checked,
 * and is put back on the next start if the new one never took its place.
 * If anything goes wrong, the app keeps using the old file and the old password, as before.
 */
class DatabaseKeyUpgrade(private val files: Files) {

    /** The file work, kept apart so the steps can be tested without a phone. */
    interface Files {
        fun exists(name: String): Boolean
        /** Renames a database and its -wal and -shm files. */
        fun rename(from: String, to: String)
        /** Deletes a database and its -wal and -shm files. */
        fun delete(name: String)
        /** Whether [name] opens and reads with [key]. */
        fun opens(name: String, key: ByteArray): Boolean
        /** Copies every table of [from] (opened with [fromKey]) into a new file [to] locked with [toKey]. */
        fun copy(from: String, fromKey: ByteArray, to: String, toKey: ByteArray)
        /** Whether both files hold the same tables with the same number of rows and the same version. */
        fun same(a: String, aKey: ByteArray, b: String, bKey: ByteArray): Boolean
    }

    /** What the last [keyFor] did, for the start-up timings. */
    var outcome: String = ""
        private set

    /** Returns the key Room should open [name] with. */
    fun keyFor(name: String, password: ByteArray): ByteArray {
        val raw = rawKey(password)
        val newCopy = "$name-directkey"
        val oldCopy = "$name-old"
        // The phone stopped between setting the old file aside and putting the new one in its place.
        if (!files.exists(name) && files.exists(oldCopy)) files.rename(oldCopy, name)
        // A fresh install: the database will be made with the direct key.
        if (!files.exists(name)) {
            files.delete(newCopy)
            outcome = "new, direct key"
            return raw
        }
        // Already moved over (also clears what a finished move left behind).
        if (files.opens(name, raw)) {
            files.delete(oldCopy)
            files.delete(newCopy)
            outcome = "direct key"
            return raw
        }
        return try {
            files.delete(newCopy)
            files.copy(name, password, newCopy, raw)
            check(files.same(name, password, newCopy, raw)) { "the copy doesn't match" }
            files.rename(name, oldCopy)
            files.rename(newCopy, name)
            files.delete(oldCopy)
            outcome = "moved to direct key"
            raw
        } catch (e: Exception) {
            outcome = "old key, move failed: ${e.message}"
            // Keep the app working exactly as before; it will try again next start.
            if (!files.exists(name) && files.exists(oldCopy)) files.rename(oldCopy, name)
            runCatching { files.delete(newCopy) }
            password
        }
    }

    companion object {
        /** SQLCipher's direct-key form: `x'` + 64 hex digits + `'`. No stretching. */
        fun rawKey(password: ByteArray): ByteArray =
            ("x'" + password.joinToString("") { "%02X".format(it) } + "'").toByteArray(Charsets.US_ASCII)
    }
}
