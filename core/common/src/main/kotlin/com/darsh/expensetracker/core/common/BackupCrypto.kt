package com.darsh.expensetracker.core.common

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * The backup file's lock (spec 2.14). The contents are compressed, then encrypted with AES-256-GCM
 * using a key made from the password with PBKDF2 (many rounds, so guessing passwords is slow).
 * GCM also detects a wrong password or a damaged file. The password itself is never stored.
 *
 * File layout: "ETBAK" + format (1 byte) + rounds (4 bytes) + salt (16) + nonce (12) + encrypted data.
 */
object BackupCrypto {
    const val MIN_PASSWORD = 8
    private val MAGIC = "ETBAK".toByteArray(Charsets.US_ASCII)
    private const val FORMAT: Byte = 1
    const val DEFAULT_ROUNDS = 310_000

    class WrongPasswordException : Exception("Wrong password")
    class NotABackupException : Exception("This isn't an Expense Tracker backup file.")

    /** Problems with a new backup password, or null when it's fine. */
    fun passwordError(password: String, repeated: String): String? = when {
        password.length < MIN_PASSWORD -> "Use at least $MIN_PASSWORD characters."
        password != repeated -> "The two passwords don't match."
        else -> null
    }

    fun encrypt(plain: ByteArray, password: CharArray, rounds: Int = DEFAULT_ROUNDS, random: SecureRandom = SecureRandom()): ByteArray {
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val header = ByteBuffer.allocate(MAGIC.size + 1 + 4 + salt.size + nonce.size)
            .put(MAGIC).put(FORMAT).putInt(rounds).put(salt).put(nonce).array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt, rounds), GCMParameterSpec(128, nonce))
        // The header is checked too, so it can't be changed without the file failing to open.
        cipher.updateAAD(header)
        return header + cipher.doFinal(gzip(plain))
    }

    /** Opens a backup. Throws [WrongPasswordException] or [NotABackupException]. */
    fun decrypt(file: ByteArray, password: CharArray): ByteArray {
        val headerSize = MAGIC.size + 1 + 4 + 16 + 12
        if (file.size <= headerSize || !file.copyOfRange(0, MAGIC.size).contentEquals(MAGIC) || file[MAGIC.size] != FORMAT) {
            throw NotABackupException()
        }
        val buf = ByteBuffer.wrap(file, MAGIC.size + 1, 4 + 16 + 12)
        val rounds = buf.int
        if (rounds !in 1..10_000_000) throw NotABackupException()
        val salt = ByteArray(16).also { buf.get(it) }
        val nonce = ByteArray(12).also { buf.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt, rounds), GCMParameterSpec(128, nonce))
        cipher.updateAAD(file, 0, headerSize)
        val packed = try {
            cipher.doFinal(file, headerSize, file.size - headerSize)
        } catch (_: AEADBadTagException) {
            throw WrongPasswordException()
        }
        return gunzip(packed)
    }

    private fun key(password: CharArray, salt: ByteArray, rounds: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, rounds, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }

    private fun gzip(data: ByteArray): ByteArray =
        ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(data) } }.toByteArray()

    private fun gunzip(data: ByteArray): ByteArray = GZIPInputStream(ByteArrayInputStream(data)).use { it.readBytes() }

    /** "expense-tracker-backup-2026-12-04.etbak" */
    fun fileName(date: java.time.LocalDate): String = "expense-tracker-backup-$date.etbak"
}
