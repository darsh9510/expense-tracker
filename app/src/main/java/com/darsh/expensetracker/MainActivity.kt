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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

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
            val own by viewModel.themeOwnColour.collectAsStateWithLifecycle()
            val haptics by viewModel.haptics.collectAsStateWithLifecycle()
            ExpenseTrackerTheme(darkTheme = dark, accent = com.darsh.expensetracker.core.designsystem.OwnColour.forChoice(accent, own), wallpaper = com.darsh.expensetracker.core.designsystem.Wallpaper.inUse(accent, android.os.Build.VERSION.SDK_INT), haptics = haptics) {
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
        // "More details" from quick add (spec 9.1): the full entry screen with what was typed.
        if (intent?.getStringExtra(EXTRA_ENTRY_TYPE) != null) {
            val prefill = com.darsh.expensetracker.feature.transactions.domain.EntryPrefill(
                type = com.darsh.expensetracker.feature.transactions.domain.EntryType.valueOf(intent.getStringExtra(EXTRA_ENTRY_TYPE)!!),
                amountPaise = intent.getLongExtra(EXTRA_ENTRY_AMOUNT, 0),
                accountId = intent.getStringExtra(EXTRA_ENTRY_ACCOUNT),
                categoryId = intent.getStringExtra(EXTRA_ENTRY_CATEGORY),
                subcategoryId = intent.getStringExtra(EXTRA_ENTRY_SUBCATEGORY),
                note = intent.getStringExtra(EXTRA_ENTRY_NOTE).orEmpty(),
                date = intent.getStringExtra(EXTRA_ENTRY_DATE) ?: java.time.LocalDate.now().toString(),
            )
            viewModel.openPrefill(prefill)
            intent.removeExtra(EXTRA_ENTRY_TYPE)
            return
        }
        // The first widget template on the app icon (spec 15.3): adds it, then opens Entries where it glows.
        intent?.getStringExtra(com.darsh.expensetracker.widget.TemplateShortcut.EXTRA_TEMPLATE)?.let { id ->
            intent.removeExtra(com.darsh.expensetracker.widget.TemplateShortcut.EXTRA_TEMPLATE)
            lifecycleScope.launch {
                com.darsh.expensetracker.widget.TemplateShortcut.run(this@MainActivity, id)?.let { viewModel.openRoute(it) }
            }
            return
        }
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

    companion object {
        private const val EXTRA_ENTRY_TYPE = "entry_type"
        private const val EXTRA_ENTRY_AMOUNT = "entry_amount"
        private const val EXTRA_ENTRY_ACCOUNT = "entry_account"
        private const val EXTRA_ENTRY_CATEGORY = "entry_category"
        private const val EXTRA_ENTRY_SUBCATEGORY = "entry_subcategory"
        private const val EXTRA_ENTRY_NOTE = "entry_note"
        private const val EXTRA_ENTRY_DATE = "entry_date"

        /** Opens the app on a new entry filled in with [prefill] (quick add's "More details", spec 9.1). */
        fun openEntry(context: android.content.Context, prefill: com.darsh.expensetracker.feature.transactions.domain.EntryPrefill): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(EXTRA_ENTRY_TYPE, prefill.type.name)
                .putExtra(EXTRA_ENTRY_AMOUNT, prefill.amountPaise)
                .putExtra(EXTRA_ENTRY_ACCOUNT, prefill.accountId)
                .putExtra(EXTRA_ENTRY_CATEGORY, prefill.categoryId)
                .putExtra(EXTRA_ENTRY_SUBCATEGORY, prefill.subcategoryId)
                .putExtra(EXTRA_ENTRY_NOTE, prefill.note)
                .putExtra(EXTRA_ENTRY_DATE, prefill.date)
    }
}
