package com.darsh.expensetracker

import com.darsh.expensetracker.core.common.StartupTimes
import android.app.Application
import com.darsh.expensetracker.feature.transactions.work.RecurringScheduler
import com.darsh.expensetracker.reminders.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.launch

/** The app process. Hilt starts here and hands every part of the app what it needs. */
@HiltAndroidApp
class ExpenseTrackerApp : Application() {
    private val widgetScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Start-up timings count from the moment Android started the app (issue 76).
        StartupTimes.originMs = System.nanoTime() / 1_000_000 - (android.os.SystemClock.uptimeMillis() - android.os.Process.getStartUptimeMillis())
        StartupTimes.mark("App created")
        // The month start day (spec 18.1), read before any screen and kept up to date: every month in the app follows it.
        widgetScope.launch {
            dagger.hilt.android.EntryPointAccessors.fromApplication(this@ExpenseTrackerApp, AppSettingsEntryPoint::class.java).appSettings()
                .observeMonthStartDay().collect { com.darsh.expensetracker.core.common.PayMonth.setDay(it) }
        }
        // Books the daily recurring entries job, and runs it once now (spec 2.7).
        RecurringScheduler.start(this)
        // Books the 9 AM reminders job, and runs it once now (spec 4.1).
        ReminderScheduler.start(this)
        // Books the next daily log reminder (spec 9.3), after Home has loaded.
        widgetScope.launch {
            kotlinx.coroutines.delay(com.darsh.expensetracker.core.common.StartupWork.DELAY_SECONDS * 1_000)
            com.darsh.expensetracker.reminders.DailyReminderScheduler.bookFromSettings(this@ExpenseTrackerApp)
            // And the Sunday evening recap (spec 13.6).
            com.darsh.expensetracker.reminders.WeeklyRecapScheduler.bookFromSettings(this@ExpenseTrackerApp)
        }
        // Keeps the home screen widget up to date while the app's process runs (spec 9.2), after Home has loaded.
        widgetScope.launch {
            kotlinx.coroutines.delay(com.darsh.expensetracker.core.common.StartupWork.DELAY_SECONDS * 1_000)
            val context = this@ExpenseTrackerApp
            if (com.darsh.expensetracker.widget.Widgets.any(context)) com.darsh.expensetracker.widget.WidgetMidnight.book(context)
            val data = dagger.hilt.android.EntryPointAccessors.fromApplication(context, com.darsh.expensetracker.widget.WidgetEntryPoint::class.java).widgetData()
            runCatching { com.darsh.expensetracker.widget.TemplateShortcut.refresh(context) }
            com.darsh.expensetracker.widget.WidgetRefresher(data.changes()) {
                if (com.darsh.expensetracker.widget.Widgets.any(context)) com.darsh.expensetracker.widget.Widgets.updateAll(context)
                // The first widget template on the app icon follows the widget's buttons (spec 15.3).
                runCatching { com.darsh.expensetracker.widget.TemplateShortcut.refresh(context) }
            }.run()
        }
    }
}

/** The settings, for the month start day at start-up (spec 18.1). */
@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface AppSettingsEntryPoint {
    // Named apart from the other entry points: two must not share a method name.
    fun appSettings(): com.darsh.expensetracker.core.database.SettingsStore
}
