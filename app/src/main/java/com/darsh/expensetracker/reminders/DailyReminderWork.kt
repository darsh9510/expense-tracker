package com.darsh.expensetracker.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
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
import com.darsh.expensetracker.core.common.ClockStyle
import com.darsh.expensetracker.core.common.DailyReminders
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.SettingsStore.Key
import com.darsh.expensetracker.core.database.dao.TransactionDao
import com.darsh.expensetracker.quickadd.QuickAddActivity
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
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import com.darsh.expensetracker.core.designsystem.R as DesignR

/** The three daily log reminders (spec 9.3): reads and writes their settings, and decides whether one shows now. */
class DailyReminderEngine @Inject constructor(
    private val settings: SettingsStore,
    private val transactions: TransactionDao,
    private val entries: com.darsh.expensetracker.feature.transactions.data.EntryRepository,
) {
    private val timeKeys = listOf(Key.DailyReminder1Time, Key.DailyReminder2Time, Key.DailyReminder3Time)
    private val onKeys = listOf(Key.DailyReminder1Enabled, Key.DailyReminder2Enabled, Key.DailyReminder3Enabled)
    private val dayKeys = listOf(Key.DailyReminder1LastDay, Key.DailyReminder2LastDay, Key.DailyReminder3LastDay)

    suspend fun slots(): List<DailyReminders.Slot> = (0..2).map { i ->
        DailyReminders.Slot(i + 1, parseTime(settings.getString(timeKeys[i]), DailyReminders.DEFAULTS[i]), settings.getBoolean(onKeys[i]))
    }

    /** Works out what to show now and remembers which reminders came round today. */
    suspend fun runDue(now: LocalDateTime = LocalDateTime.now(), zone: ZoneId = ZoneId.systemDefault()): Pair<DailyReminders.Slot, DailyReminders.Note>? {
        val slots = slots()
        val lastDays = (0..2).associate { i -> (i + 1) to settings.getString(dayKeys[i]).takeIf { it.isNotBlank() }?.let(LocalDate::parse) }
        val lastAdded = transactions.lastAddedByHandAt()
        val d = DailyReminders.decide(now, slots, lastDays, settings.getLong(Key.DailyReminderLoggedUntil), lastAdded, zone)
        d.doneToday.forEach { n -> settings.set(dayKeys[n - 1], now.toLocalDate().toString()) }
        val slot = d.show ?: return null
        // Spec 12.3: today's spent and received, and when you last added something.
        val month = java.time.YearMonth.from(now)
        val today = com.darsh.expensetracker.widget.WidgetNumbers.today(
            entries.observeMonth(month).first(), entries.observeRefundsOfMonth(month).first(), now.toLocalDate().toString(),
        )
        val note = DailyReminders.note(
            slot, slots, today.spentPaise, today.incomePaise,
            lastAdded?.let { LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), zone) }, now,
            hide = settings.getBoolean(Key.WidgetHideAmounts),
        )
        return slot to note
    }

    /** "Nothing to add": logged up to now. */
    suspend fun nothingToAdd(now: Long = System.currentTimeMillis()) {
        settings.set(Key.DailyReminderLoggedUntil, now.toString())
        // Today isn't a missed day any more (spec 13.7).
        val today = LocalDate.now()
        val checked = com.darsh.expensetracker.core.common.CatchUp.decode(settings.getString(Key.CatchUpChecked)) + today
        settings.set(Key.CatchUpChecked, com.darsh.expensetracker.core.common.CatchUp.encode(checked, today))
        // It counts towards the logging streak too (spec 17.9).
        val quiet = com.darsh.expensetracker.core.common.Streak.decode(settings.getString(Key.StreakNothingDays)) + today
        settings.set(Key.StreakNothingDays, com.darsh.expensetracker.core.common.Streak.encode(quiet, today))
    }

    companion object {
        fun parseTime(text: String, fallback: LocalTime): LocalTime = runCatching { LocalTime.parse(text) }.getOrDefault(fallback)
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface DailyReminderEntryPoint {
    // Named apart from ReminderEntryPoint.engine(): two entry points must not share a method name.
    fun dailyReminderEngine(): DailyReminderEngine
}

private fun engineOf(context: Context) =
    EntryPointAccessors.fromApplication(context.applicationContext, DailyReminderEntryPoint::class.java).dailyReminderEngine()

/** Runs at each reminder's time: shows it if nothing was added since the one before, then books the next. */
class DailyReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ClockStyle.is24Hour = android.text.format.DateFormat.is24HourFormat(applicationContext)
        val engine = engineOf(applicationContext)
        engine.runDue()?.let { (_, note) -> DailyReminderNotifier.show(applicationContext, note) }
        DailyReminderScheduler.book(applicationContext, engine.slots())
        return Result.success()
    }
}

object DailyReminderScheduler {
    private const val NAME = "daily_log_reminder"

    /** Books the next check for the next reminder that is on. Called at app start, after each run and after a settings change. */
    fun book(context: Context, slots: List<DailyReminders.Slot>, now: LocalDateTime = LocalDateTime.now()) {
        val wm = WorkManager.getInstance(context)
        val next = DailyReminders.next(now, slots)
        if (next == null) { wm.cancelUniqueWork(NAME); return }
        val request = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis().coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniqueWork(NAME, ExistingWorkPolicy.REPLACE, request)
    }

    /** Reads the settings first, for callers that don't have them. */
    fun bookFromSettings(context: Context) {
        CoroutineScope(Dispatchers.IO).launch { book(context, engineOf(context).slots()) }
    }
}

/** The reminder itself, with Add expense and Nothing to add (spec 9.3). One at a time: a new one replaces the last. */
object DailyReminderNotifier {
    const val CHANNEL = "daily_reminders"
    const val ID = 9301
    const val EXTRA_FROM_REMINDER = "from_daily_reminder"

    fun show(context: Context, note: DailyReminders.Note) {
        if (!ReminderNotifier.canNotify(context)) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Daily reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val home = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val add = QuickAddActivity.intent(context).putExtra(EXTRA_FROM_REMINDER, true)
        val nothing = Intent(context, NothingToAddReceiver::class.java)
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(DesignR.drawable.ic_notifications)
            .setContentTitle(note.title)
            .setContentText(note.text)
            // Amounts stay hidden on the lock screen (spec 12.3).
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(context, CHANNEL)
                    .setSmallIcon(DesignR.drawable.ic_notifications)
                    .setContentTitle(note.locked)
                    .build(),
            )
            .setContentIntent(PendingIntent.getActivity(context, ID, home, flags))
            .addAction(0, "Add expense", PendingIntent.getActivity(context, ID + 1, add, flags))
            .addAction(0, "Nothing to add", PendingIntent.getBroadcast(context, ID + 2, nothing, flags))
            .setAutoCancel(true)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(ID, notification) }
    }

    fun dismiss(context: Context) = NotificationManagerCompat.from(context).cancel(ID)
}

/** "Nothing to add": counts as logged up to now and closes the reminder. */
class NothingToAddReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DailyReminderNotifier.dismiss(context)
        val done = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { engineOf(context).nothingToAdd() } finally { done.finish() }
        }
    }
}
