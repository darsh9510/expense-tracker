package com.darsh.expensetracker.feature.transactions.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.feature.transactions.domain.StatementExisting
import com.darsh.expensetracker.feature.transactions.domain.StatementFile
import com.darsh.expensetracker.feature.transactions.domain.StatementMemory
import com.darsh.expensetracker.feature.transactions.domain.StatementRead
import com.darsh.expensetracker.feature.transactions.domain.StatementRow
import com.darsh.expensetracker.feature.transactions.domain.StatementRows
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

/**
 * Statement upload (spec 16.1): reads the picked file, remembers the matching, finds rows already in the app,
 * and adds the ticked rows in one database transaction. The file itself is never kept, synced or sent anywhere.
 */
class StatementImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val entries: EntryRepository,
    private val settings: SettingsStore,
) {
    /** Reads the file the user picked. Files over [MAX_BYTES] are refused. */
    suspend fun read(uri: Uri, password: String? = null): StatementRead = withContext(Dispatchers.Default) {
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BYTES) return@runCatching StatementRead.Unreadable
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: return@runCatching StatementRead.Unreadable
            StatementFile.read(bytes, password)
        }.getOrDefault(StatementRead.Unreadable)
    }

    /** The file's name as the phone shows it, for the page title. */
    fun name(uri: Uri): String = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull() ?: "Statement"

    suspend fun memories(): Map<String, StatementMemory> = StatementRows.decode(settings.getString(SettingsStore.Key.StatementLayouts))

    fun observeMemories(): Flow<Map<String, StatementMemory>> = settings.observeString(SettingsStore.Key.StatementLayouts).map(StatementRows::decode)

    /** Changes the remembered choices: a bank's account, a saved format's name, or deleting one (spec 16.3). */
    suspend fun change(block: (MutableMap<String, StatementMemory>) -> Unit) {
        val all = memories().toMutableMap()
        block(all)
        settings.set(SettingsStore.Key.StatementLayouts, StatementRows.encode(all))
    }

    suspend fun remember(header: List<String>, memory: StatementMemory) {
        val all = memories().toMutableMap()
        all[StatementRows.memoryKey(header)] = memory
        settings.set(SettingsStore.Key.StatementLayouts, StatementRows.encode(all))
    }

    /** Each side of every entry not in Trash between [from] and [to]: a transfer is money out of one account and into another. */
    suspend fun existing(from: LocalDate, to: LocalDate): List<StatementExisting> =
        db.transactionDao().sidesBetween(from.toString(), to.toString()).flatMap { e ->
            val date = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return@flatMap emptyList()
            val note = e.note.orEmpty()
            fun side(account: String?, moneyIn: Boolean) = account?.let { StatementExisting(e.id, date, e.amountPaise, it, moneyIn, note) }
            when (e.type) {
                "EXPENSE" -> listOfNotNull(side(e.accountId, false))
                "INCOME", "REFUND" -> listOfNotNull(side(e.accountId, true))
                "TRANSFER" -> listOfNotNull(side(e.accountId, false), side(e.toAccountId, true))
                else -> listOfNotNull(side(e.accountId, e.direction == "IN"))
            }
        }

    /** Adds every ready row in one go: all of them, or none if one fails. Returns the new entries' ids. */
    suspend fun add(rows: List<StatementRow>): Result<List<String>> = runCatching {
        db.withTransaction {
            rows.mapNotNull { r ->
                val form = StatementRows.form(r) ?: return@mapNotNull null
                entries.save(null, form).getOrThrow().id
            }
        }
    }

    companion object {
        const val MAX_BYTES = 20L * 1024 * 1024
    }
}
