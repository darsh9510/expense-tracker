package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.common.ClockStyle
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.RepeatGuard
import com.darsh.expensetracker.feature.transactions.domain.Templates
import com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** A widget button tapped (spec 12.4): adds the template's entry now, or says the form is needed. */
@Singleton
class TemplateQuickAdd @Inject constructor(
    private val templates: TemplateRepository,
    private val entries: EntryRepository,
    private val categories: CategoryRepository,
    private val settings: SettingsStore,
) {
    sealed interface Outcome {
        /** Saved: [entryId] and the widget's "Added …" line. */
        data class Added(val entryId: String, val text: String) : Outcome
        /** Something's missing (no amount, or an archived account or category): open a form filled from it. */
        data class NeedsForm(val templateId: String, val type: EntryType) : Outcome
        /** A second tap within 3 seconds. */
        data object Ignored : Outcome
        /** The template was deleted. */
        data object Gone : Outcome
    }

    private val guard = RepeatGuard()

    suspend fun add(templateId: String, now: LocalDateTime = LocalDateTime.now(), nowMs: Long = System.currentTimeMillis()): Outcome {
        if (!guard.allow(templateId, nowMs)) return Outcome.Ignored
        val t = templates.get(templateId) ?: return Outcome.Gone
        val liveAccounts = entries.observeAccounts().first().map { it.id }.toSet()
        val liveCategories = categories.observe().first().filter { !it.isArchived }.map { it.id }.toSet()
        val form = Templates.fill(t.draft, now.toLocalDate().toString(), now.toLocalTime().format(TIME), liveAccounts, liveCategories)
        templates.countUse(templateId)
        val amount = t.draft.amountPaise
        if (amount == null || form.validate() !is EntryForm.Result.Valid || !sameAsTemplate(t.draft, form)) return Outcome.NeedsForm(templateId, t.draft.type)
        val saved = entries.save(null, form).getOrElse { return Outcome.NeedsForm(templateId, t.draft.type) }
        val hide = settings.getBoolean(SettingsStore.Key.WidgetHideAmounts)
        val text = WidgetTemplates.addedText(t.name, amount, ClockStyle.time(now.toLocalTime()), hide)
        settings.set(SettingsStore.Key.WidgetLastAdded, listOf("open:${saved.id}", now.toLocalDate().toString(), text).joinToString(SEP))
        return Outcome.Added(saved.id, text)
    }

    /** The "Added …" line for [today], with the app route it opens (the entry), or null when there's none today. */
    suspend fun lastAdded(today: String): Pair<String, String>? {
        val parts = settings.getString(SettingsStore.Key.WidgetLastAdded).split(SEP)
        if (parts.size != 3 || parts[1] != today) return null
        return parts[0] to parts[2]
    }

    /** An archived account or category on the template was emptied by [Templates.fill]: the form is needed to pick another. */
    private fun sameAsTemplate(d: com.darsh.expensetracker.feature.transactions.domain.EntryDraft, f: EntryForm): Boolean =
        f.accountId == d.accountId && f.categoryId == d.categoryId && f.toAccountId == d.toAccountId && f.subcategoryId == d.subcategoryId

    private companion object {
        const val SEP = "|"
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }
}
