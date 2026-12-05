package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingKind
import com.darsh.expensetracker.core.common.UpcomingSource
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Recurring
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/** Each date of a recurring rule in the next 30 days (spec 6.4). Paused rules and rules without an amount are left out. */
class RecurringUpcoming @Inject constructor(private val repo: RecurringRepository) : UpcomingSource {
    override suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming> = repo.observe().first().flatMap { rule ->
        val amount = rule.draft.amountPaise ?: return@flatMap emptyList()
        if (rule.isPaused) return@flatMap emptyList()
        val flow = when (rule.draft.type) {
            EntryType.EXPENSE -> MoneyFlow.OUT
            EntryType.INCOME, EntryType.REFUND -> MoneyFlow.IN
            EntryType.TRANSFER -> MoneyFlow.MOVE
        }
        Recurring.due(rule, to).first.filter { it >= from }.map { d ->
            Upcoming(
                UpcomingKind.RECURRING, rule.id, rule.name, d, amount, flow, rule.draft.accountId,
                if (flow == MoneyFlow.IN) "Salary" else "Repeat", "$ROUTE:${rule.id}",
            )
        }
    }

    companion object {
        /** Opens the rule: "recurring_rule:<id>". */
        const val ROUTE = "recurring_rule"
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface RecurringUpcomingModule {
    @Binds @IntoSet fun upcoming(source: RecurringUpcoming): UpcomingSource
}
