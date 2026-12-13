package com.darsh.expensetracker.feature.accounts.data

import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingKind
import com.darsh.expensetracker.core.common.UpcomingSource
import com.darsh.expensetracker.core.database.CreditCardStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.LocalDate
import javax.inject.Inject

/**
 * Card payments due in the next 30 days (spec 6.4): the amount still to pay on the last statement.
 * A card paid in full, or whose next statement isn't out yet, isn't listed, because the amount isn't known.
 */
class CardUpcoming @Inject constructor(private val cards: CreditCardStore) : UpcomingSource {
    override suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming> =
        cards.current(from).values.filter { !it.account.isArchived }.mapNotNull { v ->
            val due = v.status.dueDate ?: return@mapNotNull null
            if (v.status.lastStatement == null || v.status.billedLeft <= 0 || due < from || due > to) return@mapNotNull null
            Upcoming(UpcomingKind.CARD, v.account.id, v.account.name + " bill", due, v.status.billedLeft, MoneyFlow.OUT, null, "CreditCard", "card:${v.account.id}",
                // Paid opens Pay card with the amount due (spec 14.3).
                payRoute = "pay_card:${v.account.id}:${v.status.billedLeft}")
        }
}

@Module
@InstallIn(SingletonComponent::class)
interface CardUpcomingModule {
    @Binds @IntoSet fun upcoming(source: CardUpcoming): UpcomingSource
}
