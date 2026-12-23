package com.darsh.expensetracker.feature.planning.data

import com.darsh.expensetracker.core.common.AiColumn
import com.darsh.expensetracker.core.common.AiColumnKind
import com.darsh.expensetracker.core.common.AiRow
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummaryKind
import com.darsh.expensetracker.core.common.AiSummarySource
import com.darsh.expensetracker.core.common.AiTable
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.first
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** Budgets and savings goals for the AI summary (spec 8.2), with the same rules as the Plan tab. */
class PlanningAiSource @Inject constructor(
    private val budgets: BudgetRepository,
    private val goals: GoalRepository,
) : AiSummarySource {
    override val order = 50

    override suspend fun tables(scope: AiScope): List<AiTable> = listOfNotNull(budgetTable(scope), goalTable(scope))

    /** Budget months: each month of a report (up to 3), or last month and this month for chat. */
    private fun budgetMonths(scope: AiScope): List<YearMonth> {
        val months = scope.months.map(YearMonth::from)
        return when (scope.kind) {
            AiSummaryKind.CHAT -> months.takeLast(2)
            AiSummaryKind.REPORT -> if (months.size <= 3) months else emptyList()
        }
    }

    private suspend fun budgetTable(scope: AiScope): AiTable? {
        val rows = budgetMonths(scope).flatMap { month ->
            val view = budgets.observeMonth(month).first()
            val names = view.categories.associate { it.id to it.name }
            view.statuses.map { s ->
                val name = s.categoryId?.let { names[it] } ?: BudgetRepository.ALL_NAME
                AiRow("$name, ${month.format(MONTH)}", listOf(s.limitPaise, s.spentPaise, s.percent.toLong()))
            }
        }
        if (rows.isEmpty()) return null
        return AiTable(
            "Budgets (monthly limits)",
            listOf(AiColumn("Limit"), AiColumn("Spent"), AiColumn("Used", AiColumnKind.PERCENT)),
            rows,
            note = "\"${BudgetRepository.ALL_NAME}\" is the budget for all spending together.",
        )
    }

    private suspend fun goalTable(scope: AiScope): AiTable? {
        val list = goals.observeGoals(com.darsh.expensetracker.core.common.PayMonth.of(scope.today)).first().filter { it.isActive }
        if (list.isEmpty()) return null
        return AiTable(
            "Savings goals (active)",
            listOf(AiColumn("Target"), AiColumn("Saved"), AiColumn("Left"), AiColumn("Plan a month")),
            list.map { g -> AiRow(g.name + (g.targetDate?.let { " (by $it)" } ?: ""), listOf(g.targetPaise, g.savedPaise, g.leftPaise, g.monthlyPlanPaise)) },
        )
    }

    private companion object {
        val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface PlanningAiModule {
    @Binds @IntoSet fun source(source: PlanningAiSource): AiSummarySource
}
