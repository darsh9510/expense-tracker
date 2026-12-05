package com.darsh.expensetracker.core.common

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** The backup file's encryption (spec 2.14). Few rounds here keep the tests quick; the app uses 310,000. */
class BackupCryptoTest {
    private val data = "{\"tables\":{\"transactions\":[1,2,3]}}".repeat(50).toByteArray()

    @Test fun theRightPasswordOpensTheBackup() {
        val file = BackupCrypto.encrypt(data, "correct horse".toCharArray(), rounds = 1_000)
        assertArrayEquals(data, BackupCrypto.decrypt(file, "correct horse".toCharArray()))
    }

    @Test(expected = BackupCrypto.WrongPasswordException::class)
    fun aWrongPasswordIsRefused() {
        val file = BackupCrypto.encrypt(data, "correct horse".toCharArray(), rounds = 1_000)
        BackupCrypto.decrypt(file, "wrong horse".toCharArray())
    }

    @Test(expected = BackupCrypto.WrongPasswordException::class)
    fun aChangedFileIsRefused() {
        val file = BackupCrypto.encrypt(data, "correct horse".toCharArray(), rounds = 1_000)
        file[file.size - 5] = (file[file.size - 5] + 1).toByte()
        BackupCrypto.decrypt(file, "correct horse".toCharArray())
    }

    @Test(expected = BackupCrypto.NotABackupException::class)
    fun anotherFileIsNotABackup() {
        BackupCrypto.decrypt("hello, this is a photo".toByteArray(), "anything".toCharArray())
    }

    @Test fun theContentsCantBeReadWithoutThePassword() {
        val file = BackupCrypto.encrypt(data, "correct horse".toCharArray(), rounds = 1_000)
        assertFalse(String(file, Charsets.ISO_8859_1).contains("transactions"))
    }

    @Test fun twoBackupsOfTheSameDataDiffer() {
        val a = BackupCrypto.encrypt(data, "correct horse".toCharArray(), rounds = 1_000)
        val b = BackupCrypto.encrypt(data, "correct horse".toCharArray(), rounds = 1_000)
        assertFalse(a.contentEquals(b))
    }

    @Test fun passwordsNeedEightCharactersTypedTwice() {
        assertEquals("Use at least 8 characters.", BackupCrypto.passwordError("short", "short"))
        assertEquals("The two passwords don't match.", BackupCrypto.passwordError("long enough", "long enougj"))
        assertNull(BackupCrypto.passwordError("long enough", "long enough"))
    }

    @Test fun theFileIsNamedWithTheDate() {
        assertEquals("expense-tracker-backup-2026-12-04.etbak", BackupCrypto.fileName(LocalDate.of(2026, 12, 4)))
    }
}
