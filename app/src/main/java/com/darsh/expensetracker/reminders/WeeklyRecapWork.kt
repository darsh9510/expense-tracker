package com.darsh.expensetracker.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.darsh.expensetracker.MainActivity
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.core.database.dao.TransactionDao
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.domain.WeeklyRecap
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import com.darsh.expensetracker.core.designsystem.R as DesignR

/** The Sunday evening recap (spec 13.6): reads its settings and works out what it says. */
class WeeklyRecapEngine @Inject constructor(
    private val settings: SettingsStore,
    private val transactions: TransactionDao,
    private val entries: EntryRepository,
) {
    data class Plan(val on: Boolean, val time: LocalTime, val lastShown: LocalDate?)

    suspend fun plan(): Plan = Plan(
        settings.getBoolean(Key.WeeklyRecapOn),
        DailyReminderEngine.parseTime(settings.getString(Key.WeeklyRecapTime), WeeklyRecap.DEFAULT_TIME),
        settings.getString(Key.WeeklyRecapLastDay).takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    )

    /** The recap to show now, or null when it isn't due. Marks today as shown either way once due. */
    suspend fun runDue(now: LocalDateTime = LocalDateTime.now()): WeeklyRecap.Note? {
        val p = plan()
        if (!p.on || !WeeklyRecap.isDue(now, p.time, p.lastShown)) return null
        val today = now.toLocalDate()
        settings.set(Key.WeeklyRecapLastDay, today.toString())
        val (mon, sun) = WeeklyRecap.weekOf(today)
        val lastMon = mon.minusDays(7)
        val lastSun = sun.minusDays(7)
        return WeeklyRecap.note(
            today,
            entries.observeBetween(mon.toString(), sun.toString()).first(),
            entries.observeRefundsOfExpensesBetween(mon.toString(), sun.toString()).first(),
            entries.observeBetween(lastMon.toString(), lastSun.toString()).first(),
            entries.observeRefundsOfExpensesBetween(lastMon.toString(), lastSun.toString()).first(),
            transactions.observeFirstDate().first()?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() },
            hide = settings.getBoolean(Key.WidgetHideAmounts),
        )
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WeeklyRecapEntryPoint {
    // Named apart from the other entry points: two must not share a method name.
    fun weeklyRecapEngine(): WeeklyRecapEngine
}

private fun recapEngineOf(context: Context) =
    EntryPointAccessors.fromApplication(context.applicationContext, WeeklyRecapEntryPoint::class.java).weeklyRecapEngine()

/** Runs on Sunday at the recap's time (or when the phone is next on that Sunday), then books next week's. */
class WeeklyRecapWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val engine = recapEngineOf(applicationContext)
        engine.runDue()?.let { WeeklyRecapNotifier.show(applicationContext, it) }
        WeeklyRecapScheduler.book(applicationContext, engine.plan())
        return Result.success()
    }
}

object WeeklyRecapScheduler {
    private const val NAME = "weekly_recap"

    /** Books the next Sunday check; switched off, nothing is booked. Called at app start, after each run and after a settings change. */
    fun book(context: Context, plan: WeeklyRecapEngine.Plan, now: LocalDateTime = LocalDateTime.now()) {
        val wm = WorkManager.getInstance(context)
        if (!plan.on) { wm.cancelUniqueWork(NAME); return }
        val next = WeeklyRecap.next(now, plan.time, plan.lastShown)
        val request = OneTimeWorkRequestBuilder<WeeklyRecapWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /** Reads the settings first, for callers that don't have them. */
    fun bookFromSettings(context: Context) {
        CoroutineScope(Dispatchers.IO).launch { book(context, recapEngineOf(context).plan()) }
    }
}

/** The recap notification. A tap opens Reports on This week, or Entries for an empty week. */
object WeeklyRecapNotifier {
    const val CHANNEL = "weekly_recap"
    const val ID = 13601
    /** Routes the app opens from a tapped recap (handled in AppShell). */
    const val ROUTE_REPORTS_WEEK = "open_reports_week"
    const val ROUTE_ENTRIES = "open_entries"

    fun show(context: Context, note: WeeklyRecap.Note) {
        if (!ReminderNotifier.canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Weekly recap", NotificationManager.IMPORTANCE_DEFAULT))
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(ReminderNotifier.EXTRA_ROUTE, if (note.opensEntries) ROUTE_ENTRIES else ROUTE_REPORTS_WEEK)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(DesignR.drawable.ic_notifications)
            .setContentTitle(note.title)
            .setContentText(note.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(note.text))
            // Amounts stay hidden on the lock screen, like the daily reminder (spec 12.3).
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(DesignR.drawable.ic_notifications)
                    .setContentTitle(note.locked)
                    .build(),
            )
            .setContentIntent(PendingIntent.getActivity(context, ID, open, flags))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(ID, notification) }
    }
}
