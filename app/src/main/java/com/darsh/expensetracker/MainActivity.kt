package com.darsh.expensetracker

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.graphics.Color
import android.text.format.DateFormat
import com.darsh.expensetracker.core.common.ClockStyle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.Accent
import com.darsh.expensetracker.core.designsystem.ThemeChoice
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.ComponentActivity
import com.darsh.expensetracker.core.designsystem.ExpenseTrackerTheme
import com.darsh.expensetracker.feature.transactions.work.RecurringNotifier
import com.darsh.expensetracker.reminders.ReminderNotifier
import com.darsh.expensetracker.ui.AppShell
import dagger.hilt.android.AndroidEntryPoint

/** The app's only activity. It opens straight to the app shell (spec 7.8: no fingerprint lock). */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ClockStyle.is24Hour = DateFormat.is24HourFormat(this)
        // Hide the app's preview in the recent apps list, so balances never show there.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)

        handleNotification(intent)

        setContent {
            val look by viewModel.themeLook.collectAsStateWithLifecycle()
            val dark = ThemeChoice.isDark(look, isSystemInDarkTheme())
            // The clock and battery icons at the top follow the app's look, not the phone's.
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            val accent by viewModel.themeAccent.collectAsStateWithLifecycle()
            ExpenseTrackerTheme(darkTheme = dark, accent = Accent.of(accent)) {
                AppShell(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Times follow the phone's 12 or 24-hour setting, checked again each time the app comes back.
        ClockStyle.is24Hour = DateFormat.is24HourFormat(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotification(intent)
    }

    /** A tapped "Remind me" notification opens its entry, filled in (spec 2.7). */
    private fun handleNotification(intent: Intent?) {
        // A reminder (spec 4.1) opens the screen it is about.
        intent?.getStringExtra(ReminderNotifier.EXTRA_ROUTE)?.let {
            viewModel.openRoute(it)
            intent.removeExtra(ReminderNotifier.EXTRA_ROUTE)
            return
        }
        val ruleId = intent?.getStringExtra(RecurringNotifier.EXTRA_RULE) ?: return
        val date = intent.getStringExtra(RecurringNotifier.EXTRA_DATE) ?: return
        viewModel.openRecurring(ruleId, date)
        intent.removeExtra(RecurringNotifier.EXTRA_RULE)
    }
}
