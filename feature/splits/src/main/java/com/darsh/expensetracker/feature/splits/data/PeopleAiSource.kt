package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.core.common.AiColumn
import com.darsh.expensetracker.core.common.AiRow
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummarySource
import com.darsh.expensetracker.core.common.AiTable
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Who owes whom today, for the AI summary (spec 8.2). Names are listed here as they are, and the AI module swaps
 * every person's name for "Person 1", "Person 2"… before anything is sent.
 */
class PeopleAiSource @Inject constructor(private val repo: PeopleRepository) : AiSummarySource {
    override val order = 80

    override suspend fun tables(scope: AiScope): List<AiTable> {
        val open = repo.observeAll().first().filter { it.balancePaise != 0L }.sortedByDescending { Math.abs(it.balancePaise) }
        if (open.isEmpty()) return emptyList()
        return listOf(
            AiTable(
                "People balances today", listOf(AiColumn("They owe you"), AiColumn("You owe them")),
                open.map { p -> AiRow(p.name, listOf(p.balancePaise.takeIf { it > 0 }, (-p.balancePaise).takeIf { it > 0 })) },
                total = AiRow("", listOf(open.filter { it.balancePaise > 0 }.sumOf { it.balancePaise }, open.filter { it.balancePaise < 0 }.sumOf { -it.balancePaise })),
            ),
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface PeopleAiModule {
    @Binds @IntoSet fun source(source: PeopleAiSource): AiSummarySource
}
