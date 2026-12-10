package com.darsh.expensetracker.feature.reports.data

import com.darsh.expensetracker.core.common.AiColumn
import com.darsh.expensetracker.core.common.AiRow
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummaryKind
import com.darsh.expensetracker.core.common.AiSummarySource
import com.darsh.expensetracker.core.common.AiTable
import com.darsh.expensetracker.core.database.dao.ReportDao
import com.darsh.expensetracker.feature.reports.domain.NetWorth
import com.darsh.expensetracker.feature.reports.domain.ReportAi
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.first
import java.time.YearMonth
import javax.inject.Inject

/**
 * Spending, income, accounts, tags and net worth for the AI summary (spec 8.2), worked out with the same rules as
 * the Reports tab (D-20). Notes are never read into a table.
 */
class ReportsAiSource @Inject constructor(
    private val reports: ReportRepository,
    private val netWorth: NetWorthRepository,
    private val dao: ReportDao,
) : AiSummarySource {
    override val order = 10

    override suspend fun tables(scope: AiScope): List<AiTable> {
        val from = if (scope.kind == AiSummaryKind.REPORT) scope.previousStart else scope.start
        val entries = reports.observe(from, scope.end).first()
        val categories = reports.observeCategories().first()
        val choices = reports.observeChoices().first()
        val names = ReportAi.Names(categories, choices.accounts.toMap(), choices.tags.toMap())
        val history = netWorth.observeHistory(scope.today).first().toMap()
        val snapshots = dao.snapshots().associate {
            YearMonth.parse(it.month) to NetWorth(it.cashAndBankPaise, it.investmentsPaise, it.cardDuesPaise, it.owedToYouPaise, it.youOwePaise)
        }
        val worth = snapshots + history
        return when (scope.kind) {
            AiSummaryKind.REPORT -> ReportAi.reportTables(scope, entries, names) + listOfNotNull(netWorthTable(scope, worth))
            AiSummaryKind.CHAT -> ReportAi.chatTables(scope, entries, names) + listOfNotNull(netWorthTable(scope, worth))
        }
    }

    /** Net worth at month ends: the month before and the last month of a report, or every month for chat. */
    private fun netWorthTable(scope: AiScope, worth: Map<YearMonth, NetWorth>): AiTable? {
        val last = YearMonth.from(scope.end)
        val months = when (scope.kind) {
            AiSummaryKind.REPORT -> listOf(YearMonth.from(scope.start).minusMonths(1), last)
            AiSummaryKind.CHAT -> scope.months.map(YearMonth::from)
        }
        val rows = months.mapNotNull { m ->
            worth[m]?.let { nw ->
                val label = if (m == YearMonth.from(scope.today)) "Now ($m)" else "End of $m"
                AiRow(label, listOf(nw.cashAndBankPaise, nw.investmentsPaise, nw.cardDuesPaise, nw.owedToYouPaise, nw.youOwePaise, nw.totalPaise))
            }
        }
        if (rows.isEmpty()) return null
        return AiTable(
            "Net worth",
            listOf(AiColumn("Cash and bank"), AiColumn("Investments"), AiColumn("Card dues"), AiColumn("Owed to you"), AiColumn("You owe"), AiColumn("Net worth")),
            rows,
            note = "Net worth = cash and bank + investments + owed to you - card dues - you owe.",
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface ReportsAiModule {
    @Binds @IntoSet fun source(source: ReportsAiSource): AiSummarySource
}
