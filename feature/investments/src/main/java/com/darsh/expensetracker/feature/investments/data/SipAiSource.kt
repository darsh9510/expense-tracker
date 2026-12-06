package com.darsh.expensetracker.feature.investments.data

import com.darsh.expensetracker.core.common.AiColumn
import com.darsh.expensetracker.core.common.AiRow
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummarySource
import com.darsh.expensetracker.core.common.AiTable
import com.darsh.expensetracker.feature.investments.domain.Sips
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Active SIPs and their monthly amount, for the AI summary (spec 8.2). */
class SipAiSource @Inject constructor(private val repo: InvestmentRepository) : AiSummarySource {
    override val order = 70

    override suspend fun tables(scope: AiScope): List<AiTable> {
        val active = repo.observeSips().first().filter { it.sip.status == Sips.ACTIVE && !it.sip.isDeleted }
            .mapNotNull { v -> v.current?.let { v.sip.name to it.totalPaise } }
            .sortedByDescending { it.second }
        if (active.isEmpty()) return emptyList()
        return listOf(
            AiTable(
                "Active SIPs (a month)", listOf(AiColumn("A month")),
                active.map { AiRow(it.first, listOf(it.second)) },
                total = AiRow("", listOf(active.sumOf { it.second })),
                canMerge = true,
            ),
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface SipAiModule {
    @Binds @IntoSet fun source(source: SipAiSource): AiSummarySource
}
