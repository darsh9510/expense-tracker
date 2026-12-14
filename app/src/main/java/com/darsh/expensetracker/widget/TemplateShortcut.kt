package com.darsh.expensetracker.widget

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.darsh.expensetracker.MainActivity
import com.darsh.expensetracker.R
import com.darsh.expensetracker.feature.sync.work.SyncScheduler
import com.darsh.expensetracker.feature.transactions.data.TemplateQuickAdd
import com.darsh.expensetracker.reminders.ReminderScheduler
import dagger.hilt.android.EntryPointAccessors

/**
 * Your first widget template on the app icon (spec 15.3), next to the fixed shortcuts in res/xml/shortcuts.xml.
 * Tapping it adds the entry straight away, as the widget button does.
 */
object TemplateShortcut {
    const val EXTRA_TEMPLATE = "template_shortcut"
    private const val ID_PREFIX = "template:"

    /** Shows the first widget button as a shortcut, or none. A deleted template's pinned copy says so. */
    suspend fun refresh(context: Context) {
        val data = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).widgetData()
        val first = data.buttons().firstOrNull()
        val keep = first?.let { ID_PREFIX + it.id }
        val old = ShortcutManagerCompat.getDynamicShortcuts(context).map { it.id } +
            ShortcutManagerCompat.getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED).map { it.id }
        val gone = old.filter { it.startsWith(ID_PREFIX) && it != keep }.distinct()
        if (gone.isNotEmpty()) {
            val stillThere = data.allTemplateIds()
            val deleted = gone.filter { it.removePrefix(ID_PREFIX) !in stillThere }
            if (deleted.isNotEmpty()) ShortcutManagerCompat.disableShortcuts(context, deleted, "This template was deleted")
        }
        if (first == null) { ShortcutManagerCompat.removeAllDynamicShortcuts(context); return }
        val intent = Intent(context, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra(EXTRA_TEMPLATE, first.id)
        val info = ShortcutInfoCompat.Builder(context, keep!!)
            .setShortLabel(first.label.take(25))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_template))
            .setIntent(intent)
            // After Add expense, so the order is Add expense, the template, Add income, Transfer, Search.
            .setRank(0)
            .build()
        ShortcutManagerCompat.setDynamicShortcuts(context, listOf(info))
    }

    /**
     * The shortcut was tapped: adds the template's entry. Hands back the route to open: Entries (where it glows),
     * Add entry filled from the template when it can't be added as it is, or null when it's gone.
     */
    suspend fun run(context: Context, templateId: String): String? {
        val app = context.applicationContext
        val point = EntryPointAccessors.fromApplication(app, WidgetEntryPoint::class.java)
        return when (val outcome = point.templateQuickAdd().add(templateId)) {
            is TemplateQuickAdd.Outcome.Added -> {
                com.darsh.expensetracker.core.designsystem.SavedGlow.mark(outcome.entryId, java.time.LocalDate.now().toString(), com.darsh.expensetracker.core.designsystem.SavedGlow.LONG_MS)
                ReminderScheduler.runNow(app)
                SyncScheduler.soon(app)
                if (Widgets.any(app)) Widgets.updateAll(app)
                com.darsh.expensetracker.reminders.WeeklyRecapNotifier.ROUTE_ENTRIES
            }
            is TemplateQuickAdd.Outcome.NeedsForm -> "${WidgetActions.ROUTE_ENTRY_TEMPLATE}:${outcome.templateId}"
            TemplateQuickAdd.Outcome.Ignored, TemplateQuickAdd.Outcome.Gone -> null
        }
    }
}
