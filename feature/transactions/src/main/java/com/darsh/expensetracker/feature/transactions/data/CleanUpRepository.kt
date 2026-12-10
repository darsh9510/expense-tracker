package com.darsh.expensetracker.feature.transactions.data

import android.content.Context
import com.darsh.expensetracker.core.common.DailyTask
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.dao.HistoryDao
import com.darsh.expensetracker.core.database.dao.TransactionDao
import com.darsh.expensetracker.core.database.entity.SyncTombstoneEntity
import com.darsh.expensetracker.feature.transactions.domain.CleanUp
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** The automatic clean up (spec 9.4): old Trash, history of entries deleted for good, and leftover files. */
@Singleton
class CleanUpRepository @Inject constructor(
    private val dao: TransactionDao,
    private val history: HistoryDao,
    private val entries: EntryRepository,
    private val settings: SettingsStore,
) {
    fun observeKeepDays(): Flow<Int?> = settings.observeString(SettingsStore.Key.TrashKeepDays).map(CleanUp::parse)

    suspend fun setKeepDays(days: Int?) = settings.set(SettingsStore.Key.TrashKeepDays, CleanUp.store(days))

    /** The last clean up on this phone: when, and how many entries it removed. */
    fun observeLast(): Flow<Pair<Long, Int>?> = settings.observeString(SettingsStore.Key.LastCleanUp).map(CleanUp::parseLast)

    private suspend fun trash() = dao.trashClocks().map { CleanUp.Trashed(it.id, it.deletedAt, it.refundOfId) }

    /** How many entries the next clean up would remove with [days], to ask before shortening the period. */
    suspend fun countDue(days: Int?, now: Long = System.currentTimeMillis()): Int = CleanUp.dueCount(trash(), now, days)

    /** Deletes old Trash for good, then old history. Returns the number of entries removed. */
    suspend fun run(now: Long = System.currentTimeMillis()): Int {
        val trash = trash()
        val days = CleanUp.parse(settings.getString(SettingsStore.Key.TrashKeepDays))
        val removed = CleanUp.dueCount(trash, now, days)
        CleanUp.due(trash, now, days).forEach { entries.deleteForever(it, now) }

        history.markOrphans(now)
        history.goneBefore(CleanUp.cutoff(now, CleanUp.HISTORY_DAYS)).chunked(500).forEach { ids ->
            ids.forEach { history.insertTombstone(SyncTombstoneEntity("transaction_history", it, now)) }
            history.deleteForGood(ids)
        }
        settings.set(SettingsStore.Key.LastCleanUp, CleanUp.storeLast(now, removed), now)
        return removed
    }
}

/** Runs the clean up in the daily job (spec 9.4), and removes old exports and the old safety copy. */
class CleanUpJob @Inject constructor(
    private val repository: CleanUpRepository,
    @ApplicationContext private val context: Context,
) : DailyTask {
    override suspend fun run(now: Long, zone: ZoneId): List<Notice> {
        repository.run(now)
        // CSV and PDF exports (spec 5.9) live in the cache; the "before restore" copy (2.14) in files/backups.
        File(context.cacheDir, "exports").listFiles()?.forEach { if (CleanUp.isOld(it.lastModified(), now, CleanUp.EXPORT_MAX_AGE_MS)) it.delete() }
        File(context.filesDir, "backups/before-restore.etbak").let {
            if (it.exists() && CleanUp.isOld(it.lastModified(), now, CleanUp.SAFETY_COPY_MAX_AGE_MS)) it.delete()
        }
        return emptyList()
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface CleanUpModule {
    @Binds @IntoSet fun task(job: CleanUpJob): DailyTask
}
