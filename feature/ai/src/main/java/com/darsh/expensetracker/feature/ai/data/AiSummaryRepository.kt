package com.darsh.expensetracker.feature.ai.data

import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummarySource
import com.darsh.expensetracker.core.common.AiSummaryText
import com.darsh.expensetracker.core.common.PeopleAliases
import com.darsh.expensetracker.core.database.dao.ReportDao
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** The text that goes to the AI, with people's names already hidden, and the key to show them again. */
data class AiSummary(val scope: AiScope, val text: String, val aliases: PeopleAliases) {
    /** True when there's nothing to review: no entries in the period, so no Totals table (spec 8.4). */
    val isEmpty: Boolean get() = !text.contains("## Totals") && !text.contains("## Each month")
}

/**
 * Builds the AI summary (spec 8.2) from every feature's tables, in their order, cut to the size cap, with every
 * person's name swapped for "Person 1", "Person 2"…
 */
@Singleton
class AiSummaryRepository @Inject constructor(
    private val sources: Set<@JvmSuppressWildcards AiSummarySource>,
    private val reports: ReportDao,
) {
    suspend fun build(scope: AiScope): AiSummary {
        val tables = sources.sortedBy { it.order }.flatMap { it.tables(scope) }
        val aliases = PeopleAliases(reports.observePeople().first().map { it.name })
        return AiSummary(scope, aliases.hide(AiSummaryText.fit(scope, tables)), aliases)
    }
}
