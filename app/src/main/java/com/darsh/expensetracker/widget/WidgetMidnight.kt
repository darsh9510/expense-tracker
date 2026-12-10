package com.darsh.expensetracker.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Just after midnight the widget's "today" goes back to ₹0 (spec 9.2). Books itself for the next night. */
class WidgetMidnightWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (Widgets.any(applicationContext)) Widgets.updateAll(applicationContext)
        WidgetMidnight.book(applicationContext, replace = true)
        return Result.success()
    }
}

object WidgetMidnight {
    private const val NAME = "widget_midnight"

    /** Milliseconds from [now] to one minute past the next midnight. */
    fun delayMs(now: LocalDateTime): Long =
        Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay().plusMinutes(1)).toMillis()

    fun book(context: Context, replace: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<WidgetMidnightWorker>()
            .setInitialDelay(delayMs(LocalDateTime.now()), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NAME, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }
}
