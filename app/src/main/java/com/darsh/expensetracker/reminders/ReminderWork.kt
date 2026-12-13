package com.darsh.expensetracker.reminders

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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.Reminders
import com.darsh.expensetracker.core.database.ReminderEngine
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.ZoneId
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import com.darsh.expensetracker.core.designsystem.R as DesignR

/** Lets the background job reach the reminder system. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun engine(): ReminderEngine
}

/**
 * The 9 AM job (spec 4.1). It shows every reminder that is due, then books itself for the next 9 AM.
 * WorkManager keeps the booking through a phone restart.
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val engine = EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java).engine()
        ReminderNotifier.show(applicationContext, engine.runDue())
        if (tags.contains(ReminderScheduler.DAILY)) ReminderScheduler.bookNext(applicationContext, replace = true)
        return Result.success()
    }
}

object ReminderScheduler {
    const val DAILY = "reminders_daily"
    private const val NOW = "reminders_now"

    /** Called when the app starts: runs the job once, after Home has loaded (issue 76), and makes sure the 9 AM run is booked. */
    fun start(context: Context) {
        val wm = WorkManager.getInstance(context)
        val once = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(com.darsh.expensetracker.core.common.StartupWork.DELAY_SECONDS, TimeUnit.SECONDS)
            .build()
        wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, once)
        bookNext(context, replace = false)
    }

    /** Runs the job once now, for example after an entry is saved, so budget alerts show straight away (spec 6.1). */
    fun runNow(context: Context) {
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NOW, ExistingWorkPolicy.APPEND_OR_REPLACE, OneTimeWorkRequestBuilder<ReminderWorker>().build())
    }

    /** Books the job for the next 9 AM. Keeps an existing booking unless [replace]. */
    fun bookNext(context: Context, replace: Boolean) {
        val delay = Reminders.delayToNextRun(System.currentTimeMillis(), ZoneId.systemDefault())
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(DAILY)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(DAILY, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }
}

/** Shows reminders as notifications. A tap opens the app on the screen the reminder is about. */
object ReminderNotifier {
    const val EXTRA_ROUTE = "open_route"
    const val EXTRA_NOTIFICATION = "notification_id"

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(context: Context, notices: List<Notice>) {
        if (notices.isEmpty() || !canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        notices.map { it.channel }.distinct().forEach {
            manager.createNotificationChannel(NotificationChannel(it.id, it.title, NotificationManager.IMPORTANCE_DEFAULT))
        }
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: return
        notices.forEach { n ->
            val key = "${n.channel.id}:${n.title}:${n.openRoute}".hashCode()
            val intent = Intent(launch).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                n.openRoute?.let { putExtra(EXTRA_ROUTE, it) }
            }
            val pi = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            val pending = PendingIntent.getActivity(context, key, intent, pi)
            val builder = NotificationCompat.Builder(context, n.channel.id)
                .setSmallIcon(DesignR.drawable.ic_notifications)
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
                .setContentIntent(pending)
                .setAutoCancel(true)
            // Buttons, such as WhatsApp and Later on a chase reminder (spec 14.4).
            n.actions.forEachIndexed { i, a ->
                val code = key + i + 1
                val action = if (a.inBackground) {
                    PendingIntent.getBroadcast(
                        context, code,
                        Intent(context, NoticeActionReceiver::class.java).putExtra(EXTRA_ROUTE, a.route).putExtra(EXTRA_NOTIFICATION, key),
                        pi,
                    )
                } else {
                    PendingIntent.getActivity(
                        context, code,
                        Intent(launch).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(EXTRA_ROUTE, a.route)
                        },
                        pi,
                    )
                }
                builder.addAction(0, a.label, action)
            }
            runCatching { NotificationManagerCompat.from(context).notify(key, builder.build()) }
        }
    }
}

/** Lets a notification button reach the chase reminders (spec 14.4). */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface NoticeActionEntryPoint {
    fun chase(): com.darsh.expensetracker.feature.splits.data.ChaseRepository
}

/**
 * A notification button that works without opening the app. "Later" on a chase reminder moves it 3 days on and
 * closes the notification (spec 14.4).
 */
class NoticeActionReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val route = intent.getStringExtra(ReminderNotifier.EXTRA_ROUTE) ?: return
        val id = intent.getIntExtra(ReminderNotifier.EXTRA_NOTIFICATION, 0)
        NotificationManagerCompat.from(context).cancel(id)
        val done = goAsync()
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            try {
                if (route.startsWith(com.darsh.expensetracker.core.common.ChaseReminders.ROUTE_LATER + ":")) {
                    EntryPointAccessors.fromApplication(context.applicationContext, NoticeActionEntryPoint::class.java)
                        .chase().later(route.substringAfter(":"))
                }
            } finally {
                done.finish()
            }
        }
    }
}
