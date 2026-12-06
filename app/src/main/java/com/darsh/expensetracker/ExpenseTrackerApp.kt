package com.darsh.expensetracker

import com.darsh.expensetracker.core.common.StartupTimes
import android.app.Application
import com.darsh.expensetracker.feature.transactions.work.RecurringScheduler
import com.darsh.expensetracker.reminders.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp

/** The app process. Hilt starts here and hands every part of the app what it needs. */
@HiltAndroidApp
class ExpenseTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Start-up timings count from the moment Android started the app (issue 76).
        StartupTimes.originMs = System.nanoTime() / 1_000_000 - (android.os.SystemClock.uptimeMillis() - android.os.Process.getStartUptimeMillis())
        StartupTimes.mark("App created")
        // Books the daily recurring entries job, and runs it once now (spec 2.7).
        RecurringScheduler.start(this)
        // Books the 9 AM reminders job, and runs it once now (spec 4.1).
        ReminderScheduler.start(this)
    }
}
