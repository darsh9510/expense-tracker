package com.darsh.expensetracker.feature.subscriptions.data

import com.darsh.expensetracker.core.common.AiColumn
import com.darsh.expensetracker.core.common.AiRow
import com.darsh.expensetracker.core.common.AiScope
import com.darsh.expensetracker.core.common.AiSummarySource
import com.darsh.expensetracker.core.common.AiTable
import com.darsh.expensetracker.feature.subscriptions.domain.BillingCycle
import com.darsh.expensetracker.feature.subscriptions.domain.Subscriptions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** Active subscriptions and what they cost a month, for the AI summary (spec 8.2). */
class SubscriptionAiSource @Inject constructor(private val repo: SubscriptionRepository) : AiSummarySource {
    override val order = 60

    override suspend fun tables(scope: AiScope): List<AiTable> {
        val active = repo.observeAll().first().filter { it.isActive && !it.isDeleted }
        if (active.isEmpty()) return emptyList()
        val rows = active.map { it.name to Subscriptions.monthlyPaise(it.amountPaise, BillingCycle.from(it.billingCycle)) }
            .sortedByDescending { it.second }
        val total = Subscriptions.totals(active.map { it.amountPaise to BillingCycle.from(it.billingCycle) })
        return listOf(
            AiTable(
                "Active subscriptions (cost a month)", listOf(AiColumn("A month")),
                rows.map { AiRow(it.first, listOf(it.second)) },
                total = AiRow("", listOf(total.monthlyPaise)),
                canMerge = true,
            ),
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface SubscriptionAiModule {
    @Binds @IntoSet fun source(source: SubscriptionAiSource): AiSummarySource
}
