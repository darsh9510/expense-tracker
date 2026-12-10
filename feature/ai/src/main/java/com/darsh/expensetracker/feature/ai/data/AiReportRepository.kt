package com.darsh.expensetracker.feature.ai.data

import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.database.dao.AiDao
import com.darsh.expensetracker.core.database.entity.AiReportEntity
import com.darsh.expensetracker.feature.ai.domain.AiFailure
import com.darsh.expensetracker.feature.ai.domain.AiResult
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What happened when a review was asked for. */
sealed interface WriteResult {
    /** No entries in the period: nothing to review, and the AI wasn't asked. */
    data object Empty : WriteResult
    data class Saved(val id: String) : WriteResult
    data class Failed(val failure: AiFailure) : WriteResult
}

/** AI reviews (specs 8.3 and 8.4): builds the summary, asks the AI, saves the answer. */
@Singleton
class AiReportRepository @Inject constructor(
    private val dao: AiDao,
    private val summaries: AiSummaryRepository,
    private val client: AiClient,
) {
    fun observeReports(): Flow<List<AiReportEntity>> = dao.observeReports()

    suspend fun get(id: String): AiReportEntity? = dao.report(id)

    suspend fun write(scope: AiScope, monthly: Boolean, now: Long = System.currentTimeMillis()): WriteResult {
        val summary = summaries.build(scope)
        if (summary.isEmpty) return WriteResult.Empty
        return when (val r = client.report(summary.text, monthly)) {
            is AiResult.Failed -> WriteResult.Failed(r.failure)
            is AiResult.Answer -> {
                val id = UUID.randomUUID().toString()
                dao.upsertReport(
                    AiReportEntity(
                        id = id, createdAt = now, updatedAt = now,
                        kind = if (monthly) MONTHLY else ON_DEMAND,
                        periodStart = scope.start.toString(), periodEnd = scope.end.toString(),
                        // People's names go back in where the AI wrote "Person 1" (spec 8.2).
                        content = summary.aliases.show(r.text),
                        model = r.model,
                    ),
                )
                WriteResult.Saved(id)
            }
        }
    }

    /** Whether the month starting on [periodStart] already has an automatic review (spec 8.3). */
    suspend fun hasMonthly(periodStart: String): Boolean = dao.monthlyCount(periodStart) > 0

    suspend fun delete(id: String, now: Long = System.currentTimeMillis()) = dao.setReportDeleted(id, true, now, now)

    suspend fun undoDelete(id: String, now: Long = System.currentTimeMillis()) = dao.setReportDeleted(id, false, null, now)

    companion object {
        const val MONTHLY = "MONTHLY"
        const val ON_DEMAND = "ON_DEMAND"
    }
}
