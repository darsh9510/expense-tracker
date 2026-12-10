package com.darsh.expensetracker.feature.transactions.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.darsh.expensetracker.feature.transactions.data.DueReminder
import com.darsh.expensetracker.feature.transactions.data.RecurringRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import com.darsh.expensetracker.core.designsystem.R as DesignR

/** Lets the background job reach the app's recurring rules. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface RecurringEntryPoint {
    fun recurring(): RecurringRepository
}

/**
 * The background job (spec 2.7). Android runs it about once a day, even when the app isn't opened,
 * and it makes every entry that is due, catching up on missed days.
 */
class RecurringWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = EntryPointAccessors.fromApplication(applicationContext, RecurringEntryPoint::class.java).recurring()
        RecurringNotifier.show(applicationContext, repo.runDue())
        return Result.success()
    }
}

object RecurringScheduler {
    private const val DAILY = "recurring_daily"
    private const val NOW = "recurring_now"

    /** Called when the app starts: keeps the daily job booked, and runs it once, after Home has loaded (issue 76). */
    fun start(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<RecurringWorker>(1, TimeUnit.DAYS).build())
        val once = OneTimeWorkRequestBuilder<RecurringWorker>()
            .setInitialDelay(com.darsh.expensetracker.core.common.StartupWork.DELAY_SECONDS, TimeUnit.SECONDS)
            .build()
        wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.KEEP, once)
    }
}

/** The "Remind me" notification: tapping it opens the entry filled in, ready to save. */
object RecurringNotifier {
    const val CHANNEL = "recurring"
    const val EXTRA_RULE = "open_recurring_rule"
    const val EXTRA_DATE = "open_recurring_date"

    fun show(context: Context, reminders: List<DueReminder>) {
        if (reminders.isEmpty()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Recurring entries", NotificationManager.IMPORTANCE_DEFAULT))
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        reminders.forEach { r ->
            val key = "${r.ruleId}:${r.date}".hashCode()
            val intent = Intent(launch).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_RULE, r.ruleId)
                putExtra(EXTRA_DATE, r.date)
            }
            val pending = PendingIntent.getActivity(context, key, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val text = if (r.couldNotAdd) "Couldn't add it by itself: an account or category needs picking. Tap to finish it."
            else "Tap to check it and add it."
            val n = NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(DesignR.drawable.ic_repeat)
                .setContentTitle("${r.name} is due")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build()
            runCatching { NotificationManagerCompat.from(context).notify(key, n) }
        }
    }
}
