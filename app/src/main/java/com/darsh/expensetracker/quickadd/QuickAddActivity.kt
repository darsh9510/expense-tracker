package com.darsh.expensetracker.quickadd

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.AppViewModel
import com.darsh.expensetracker.MainActivity
import com.darsh.expensetracker.core.common.ClockStyle
import com.darsh.expensetracker.core.designsystem.Accent
import com.darsh.expensetracker.core.designsystem.ExpenseTrackerTheme
import com.darsh.expensetracker.core.designsystem.ThemeChoice
import com.darsh.expensetracker.feature.sync.work.SyncScheduler
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.ui.QuickAddScreen
import com.darsh.expensetracker.feature.transactions.ui.QuickAddViewModel
import com.darsh.expensetracker.reminders.ReminderScheduler
import dagger.hilt.android.AndroidEntryPoint

/**
 * Quick add (spec 9.1): a card over the home screen, without opening the full app behind it.
 * Opened by the app icon's long-press shortcuts, the widget (9.2) and the daily reminder (9.3).
 * Only one exists at a time: opening it again brings back the same card.
 */
@AndroidEntryPoint
class QuickAddActivity : ComponentActivity() {
    private val app: AppViewModel by viewModels()
    private val quick: QuickAddViewModel by viewModels()
    private var type by mutableStateOf(EntryType.EXPENSE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        ClockStyle.is24Hour = android.text.format.DateFormat.is24HourFormat(this)
        type = typeOf(intent)
        templateOf(intent)?.let { quick.startFromTemplate(it) }
        // Opened from a daily reminder's Add expense (spec 9.3): the reminder has done its job.
        if (intent.getBooleanExtra(com.darsh.expensetracker.reminders.DailyReminderNotifier.EXTRA_FROM_REMINDER, false)) {
            com.darsh.expensetracker.reminders.DailyReminderNotifier.dismiss(this)
        }
        setContent {
            val look by app.themeLook.collectAsStateWithLifecycle()
            val accent by app.themeAccent.collectAsStateWithLifecycle()
            val own by app.themeOwnColour.collectAsStateWithLifecycle()
            val haptics by app.haptics.collectAsStateWithLifecycle()
            ExpenseTrackerTheme(darkTheme = ThemeChoice.isDark(look, isSystemInDarkTheme()), accent = com.darsh.expensetracker.core.designsystem.OwnColour.forChoice(accent, own), wallpaper = com.darsh.expensetracker.core.designsystem.Wallpaper.inUse(accent, android.os.Build.VERSION.SDK_INT), haptics = haptics) {
                QuickAddScreen(
                    viewModel = quick,
                    type = type,
                    // No pop-up message after saving (D-44): the card just closes.
                    onSaved = { _ ->
                        // The same follow-ups as an entry saved in the app: budget alerts and sync (spec 9.1).
                        ReminderScheduler.runNow(applicationContext)
                        SyncScheduler.soon(applicationContext)
                        finish()
                    },
                    onMoreDetails = { prefill ->
                        startActivity(MainActivity.openEntry(this, prefill))
                        finish()
                    },
                    onClose = { finish() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        type = typeOf(intent)
        templateOf(intent)?.let { quick.startFromTemplate(it) }
    }

    companion object {
        const val EXTRA_TYPE = "type"
        /** A widget button whose template has no amount (spec 12.4). */
        const val EXTRA_TEMPLATE = "template"

        private fun templateOf(intent: Intent?): String? = intent?.getStringExtra(EXTRA_TEMPLATE)

        /** Opens quick add filled from a template (spec 12.4). */
        fun fromTemplate(context: Context, templateId: String, type: EntryType): Intent =
            intent(context, type).putExtra(EXTRA_TEMPLATE, templateId).setData(android.net.Uri.parse("expensetracker://template/$templateId"))

        private fun typeOf(intent: Intent?): EntryType =
            if (intent?.getStringExtra(EXTRA_TYPE) == EntryType.INCOME.name) EntryType.INCOME else EntryType.EXPENSE

        /** Opens quick add for an expense, or for income. */
        fun intent(context: Context, type: EntryType = EntryType.EXPENSE): Intent =
            Intent(context, QuickAddActivity::class.java)
                .putExtra(EXTRA_TYPE, type.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}

