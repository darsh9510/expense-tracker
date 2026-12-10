package com.darsh.expensetracker

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.darsh.expensetracker.core.common.StartupWork
import com.darsh.expensetracker.feature.sync.work.SyncScheduler
import com.darsh.expensetracker.feature.transactions.work.RecurringScheduler
import com.darsh.expensetracker.reminders.ReminderScheduler
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Issue 76: the jobs that run each time the app opens wait until Home has loaded,
 * so they don't hold up your data at start.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class StartupWorkTest {
    private val context: Application = ApplicationProvider.getApplicationContext()

    @Before fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    private fun delayOf(uniqueName: String): Long =
        WorkManager.getInstance(context).getWorkInfosForUniqueWork(uniqueName).get().single().initialDelayMillis

    @Test fun recurringEntriesWaitAtStart() {
        RecurringScheduler.start(context)
        assertTrue(delayOf("recurring_now") >= StartupWork.DELAY_SECONDS * 1_000)
    }

    @Test fun remindersWaitAtStart() {
        ReminderScheduler.start(context)
        assertTrue(delayOf("reminders_now") >= StartupWork.DELAY_SECONDS * 1_000)
    }

    @Test fun syncWaitsAtStart() {
        SyncScheduler.start(context)
        assertTrue(delayOf("sync_soon") >= StartupWork.DELAY_SECONDS * 1_000)
    }

    @Test fun theWaitIsShort() {
        assertTrue(StartupWork.DELAY_SECONDS in 3..15)
    }
}
