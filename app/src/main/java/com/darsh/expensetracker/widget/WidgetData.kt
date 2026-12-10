package com.darsh.expensetracker.widget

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
) {
    suspend fun load(today: LocalDate = LocalDate.now()): WidgetNumbers {
        val month = YearMonth.from(today)
        val (balances, spend) = budgets.balancesAndSpendAccounts()
        val accounts = balances.filter { !it.isArchived } // as Home shows them
        val safe = runCatching {
            Planner.safeToSpend(
                today, spend, upcoming.list(today),
                goals.observeGoals(month).first().sumOf { Goals.planLeftThisMonth(it) },
            ).totalPaise
        }.getOrNull()
        return WidgetNumbers.of(
            entries.observeMonth(month).first(), entries.observeRefundsOfMonth(month).first(),
            today.toString(), safe, hasAccounts = accounts.isNotEmpty(),
            accounts = accounts.sortedBy { it.sortOrder }.map { WidgetAccount(it.name, it.balancePaise, it.type == "CREDIT_CARD") },
        )
    }

    suspend fun hideAmounts(): Boolean = settings.getBoolean(SettingsStore.Key.WidgetHideAmounts)

    suspend fun background(): WidgetBackground = WidgetBackground.of(settings.getString(SettingsStore.Key.WidgetBackground))

    /** Changes whenever anything the widget shows could have changed. */
    fun changes(month: YearMonth = YearMonth.now()): Flow<Any> = combine(
        entries.observeMonth(month), entries.observeRefundsOfMonth(month), entries.observeAccounts(),
        settings.observeBoolean(SettingsStore.Key.WidgetHideAmounts),
        settings.observeString(SettingsStore.Key.WidgetBackground),
    ) { a, b, c, d, e -> listOf(a, b, c, d, e) }
}

/** Lets the widget, which Hilt can't build, reach its data. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun widgetData(): WidgetData
}
