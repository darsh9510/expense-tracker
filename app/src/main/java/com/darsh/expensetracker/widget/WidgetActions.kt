package com.darsh.expensetracker.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.feature.sync.work.SyncScheduler
import com.darsh.expensetracker.feature.transactions.data.TemplateQuickAdd
import com.darsh.expensetracker.reminders.ReminderScheduler
import dagger.hilt.android.EntryPointAccessors

/** A template button on the widget (spec 12.4): one tap adds the template's entry, dated now. */
class AddTemplateAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[TEMPLATE] ?: return
        val app = context.applicationContext
        val point = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java)
        when (val outcome = point.templateQuickAdd().add(id)) {
            is TemplateQuickAdd.Outcome.Added -> {
                // It glows the next time the app shows a list it's in (spec 12.10).
                com.darsh.expensetracker.core.designsystem.SavedGlow.mark(outcome.entryId, java.time.LocalDate.now().toString(), com.darsh.expensetracker.core.designsystem.SavedGlow.LONG_MS)
                // The same follow-ups as quick add: budget alerts and sync (spec 9.1).
                ReminderScheduler.runNow(app)
                SyncScheduler.soon(app)
            }
            is TemplateQuickAdd.Outcome.NeedsForm -> {
                // An archived account or category: the line under the buttons opens Add entry filled from it.
                point.settingsStore().set(
                    SettingsStore.Key.WidgetLastAdded,
                    listOf("${WidgetActions.ROUTE_ENTRY_TEMPLATE}:${outcome.templateId}", java.time.LocalDate.now().toString(), "Tap to finish this one").joinToString("|"),
                )
            }
            TemplateQuickAdd.Outcome.Ignored, TemplateQuickAdd.Outcome.Gone -> Unit
        }
        Widgets.updateAll(app)
    }

    companion object {
        val TEMPLATE = ActionParameters.Key<String>("template")
    }
}

object WidgetActions {
    /** Matches AppShell's route that opens Add entry filled from a template. */
    const val ROUTE_ENTRY_TEMPLATE = "entry_template"
}
