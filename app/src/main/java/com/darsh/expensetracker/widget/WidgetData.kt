package com.darsh.expensetracker.widget

import kotlinx.coroutines.async
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.data.GoalRepository
import com.darsh.expensetracker.feature.planning.data.UpcomingRepository
import com.darsh.expensetracker.feature.planning.domain.Goals
import com.darsh.expensetracker.feature.planning.domain.Planner
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** Reads the widget's numbers from the same places as Home and the Plan tab (spec 9.2). Writes nothing. */
class WidgetData @Inject constructor(
    private val entries: EntryRepository,
    private val budgets: BudgetRepository,
    private val upcoming: UpcomingRepository,
    private val goals: GoalRepository,
    private val settings: SettingsStore,
    private val templates: com.darsh.expensetracker.feature.transactions.data.TemplateRepository,
    private val quickAdd: com.darsh.expensetracker.feature.transactions.data.TemplateQuickAdd,
    private val yearly: com.darsh.expensetracker.feature.planning.data.YearlyCostRepository,
) {
    suspend fun load(today: LocalDate = LocalDate.now()): WidgetNumbers {
        // The widget can run before the app has read the month start day (spec 18.1).
        com.darsh.expensetracker.core.common.PayMonth.setDay(settings.monthStartDay())
        val month = com.darsh.expensetracker.core.common.PayMonth.now(today)
        // The reads don't depend on each other, so they run side by side: the widget updates sooner.
        return kotlinx.coroutines.coroutineScope {
            val balancesJob = async { budgets.balancesAndSpendAccounts() }
            val upcomingJob = async { runCatching { upcoming.list(today) } }
            val goalsJob = async { runCatching { goals.observeGoals(month).first().sumOf { Goals.planLeftThisMonth(it) } } }
            val yearlyJob = async { runCatching { com.darsh.expensetracker.feature.planning.domain.YearlyCosts.putAsideThisMonth(yearly.observe().first(), today) } }
            val monthJob = async { entries.observeMonth(month).first() }
            val refundsJob = async { entries.observeRefundsOfMonth(month).first() }
            val buttonsJob = async { buttons() }
            val addedJob = async { quickAdd.lastAdded(today.toString())?.let { (route, text) -> WidgetAdded(text, route) } }
            val (balances, spend) = balancesJob.await()
            val accounts = balances.filter { !it.isArchived } // as Home shows them
            val safe = runCatching {
                Planner.safeToSpend(today, spend, upcomingJob.await().getOrThrow(), goalsJob.await().getOrThrow(), yearlyJob.await().getOrThrow()).totalPaise
            }.getOrNull()
            WidgetNumbers.of(
                monthJob.await(), refundsJob.await(),
                today.toString(), safe, hasAccounts = accounts.isNotEmpty(),
                accounts = accounts.sortedBy { it.sortOrder }.map { WidgetAccount(it.name, it.balancePaise, it.type == "CREDIT_CARD") },
            ).copy(buttons = buttonsJob.await(), added = addedJob.await())
        }
    }

    /** The chosen templates as buttons (spec 12.4). Deleted ones drop off. */
    suspend fun buttons(): List<WidgetButton> {
        val hide = hideAmounts()
        val ids = com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.decode(settings.getString(SettingsStore.Key.WidgetTemplates))
        return com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.pick(ids, templates.observe().first()) { it.id }.map { t ->
            val d = t.draft
            val simple = d.type in com.darsh.expensetracker.feature.transactions.domain.QuickAdd.types && d.split == null
            WidgetButton(
                id = t.id,
                label = com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates.label(t.name, d.amountPaise, hide),
                type = d.type.name,
                opensCard = d.amountPaise == null && simple,
                opensApp = d.amountPaise == null && !simple,
            )
        }
    }

    /** Every template's id, so a shortcut can tell a deleted template from one taken off the widget (spec 15.3). */
    suspend fun allTemplateIds(): Set<String> = templates.observe().first().map { it.id }.toSet()

    suspend fun hideAmounts(): Boolean = settings.getBoolean(SettingsStore.Key.WidgetHideAmounts)

    suspend fun background(): WidgetBackground = WidgetBackground.of(settings.getString(SettingsStore.Key.WidgetBackground))

    /** Changes whenever anything the widget shows could have changed. */
    fun changes(month: YearMonth = com.darsh.expensetracker.core.common.PayMonth.now()): Flow<Any> = combine(
        listOf(
            settings.observeString(SettingsStore.Key.MonthStartDay),
            entries.observeMonth(month), entries.observeRefundsOfMonth(month), entries.observeAccounts(),
            settings.observeBoolean(SettingsStore.Key.WidgetHideAmounts),
            settings.observeString(SettingsStore.Key.WidgetBackground),
            // Spec 12.4: the buttons and the "Added" line.
            settings.observeString(SettingsStore.Key.WidgetTemplates),
            settings.observeString(SettingsStore.Key.WidgetLastAdded),
            templates.observe(),
        ),
    ) { it.toList() }
}

/** Lets the widget, which Hilt can't build, reach its data. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    /** A template button tapped (spec 12.4). */
    fun templateQuickAdd(): com.darsh.expensetracker.feature.transactions.data.TemplateQuickAdd
    fun settingsStore(): SettingsStore

    fun widgetData(): WidgetData
}
