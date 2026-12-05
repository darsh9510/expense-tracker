package com.darsh.expensetracker.feature.investments.data

import com.darsh.expensetracker.feature.investments.domain.Amfi
import com.darsh.expensetracker.feature.investments.domain.AmfiScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads AMFI's public NAV file (spec 6.7). This is the app's only use of the internet: one public file,
 * and nothing about you is sent. Uses Android's own web client, so no library is added (D-13).
 * The full list is kept in memory for a short while, for the fund search, and is never saved.
 */
@Singleton
class AmfiClient @Inject constructor() {
    private val lock = Mutex()
    private var cached: List<AmfiScheme>? = null
    private var cachedAt = 0L

    /** The whole list. Throws when offline or when the file doesn't look right. */
    suspend fun schemes(maxAgeMs: Long = 30 * 60_000L): List<AmfiScheme> = lock.withLock {
        val now = System.currentTimeMillis()
        cached?.takeIf { now - cachedAt < maxAgeMs }?.let { return@withLock it }
        val list = withContext(Dispatchers.IO) {
            val conn = URL(Amfi.URL).openConnection() as HttpURLConnection
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            try {
                check(conn.responseCode == 200) { "AMFI answered ${conn.responseCode}" }
                conn.inputStream.bufferedReader().useLines { Amfi.parseOrFail(it) }
            } finally {
                conn.disconnect()
            }
        }
        cached = list
        cachedAt = now
        list
    }
}
