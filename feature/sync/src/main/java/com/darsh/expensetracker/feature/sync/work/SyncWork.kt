package com.darsh.expensetracker.feature.sync.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.darsh.expensetracker.feature.sync.data.SyncEngine
import com.darsh.expensetracker.feature.sync.domain.SyncResult
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/** Lets the background job reach the sync engine. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SyncEntryPoint {
    fun syncEngine(): SyncEngine
}

/** Runs one sync (spec 7.4). Android only starts it when the phone is online. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val engine = EntryPointAccessors.fromApplication(applicationContext, SyncEntryPoint::class.java).syncEngine()
        return when (engine.run()) {
            is SyncResult.Done, SyncResult.SignedOut, SyncResult.NotSetUp -> Result.success()
            SyncResult.Offline, is SyncResult.Failed -> Result.retry()
        }
    }
}

/** When sync runs: soon after a change, when the app opens, every 6 hours, and on Sync now (spec 7.4). */
object SyncScheduler {
    private const val SOON = "sync_soon"
    private const val PERIODIC = "sync_every_6_hours"
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /**
     * Syncs a few seconds from now. If a sync is already waiting or running, that one is kept: it never
     * interrupts a sync, and changes made meanwhile go up on the next run.
     */
    fun soon(context: Context, delaySeconds: Long = 5) {
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(online)
            .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(SOON, ExistingWorkPolicy.KEEP, request)
    }

    /** Called when the app opens: syncs once Home has loaded (issue 76) and makes sure the 6-hourly run is booked. */
    fun start(context: Context) {
        soon(context, delaySeconds = com.darsh.expensetracker.core.common.StartupWork.DELAY_SECONDS)
        val periodic = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(online).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
    }
}
