package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingKind
import com.darsh.expensetracker.core.common.UpcomingSource
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * Entries you saved with a later date (spec 21.1). They count by themselves on that date, so there is no Paid button.
 * A bill someone else will pay moves no money of yours, so it isn't listed.
 */
class PlannedUpcoming @Inject constructor(private val entries: EntryRepository) : UpcomingSource {
    override suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming> {
        val planned = entries.planned(from, to).filter { it.accountId != null }
        if (planned.isEmpty()) return emptyList()
        val rows = entries.observeBetween(from.toString(), to.toString()).first().associateBy { it.id }
        return planned.map { t ->
            Upcoming(
                UpcomingKind.PLANNED, t.id, rows[t.id]?.let(::name) ?: "Planned entry", LocalDate.parse(t.date), t.amountPaise,
                flow(t.type, t.direction), t.accountId, "Calendar", openRoute = "$ROUTE:${t.id}",
            )
        }
    }

    companion object {
        /** Opens the entry's page: "entry_view:<id>". */
        const val ROUTE = "entry_view"

        /** The note, or what the entry is when it has none. */
        fun name(e: EntryRow): String = e.note?.takeIf { it.isNotBlank() } ?: when {
            e.isDebt -> e.debtTitle
            e.isTransfer -> "Transfer to ${e.toAccountName}"
            e.isRefund -> "Refund"
            else -> e.subcategoryName ?: e.categoryName ?: if (e.isIncome) "Income" else "Expense"
        }

        fun flow(type: String, direction: String?): MoneyFlow = when (type) {
            "TRANSFER" -> MoneyFlow.MOVE
            "INCOME", "REFUND" -> MoneyFlow.IN
            "DEBT" -> if (direction == "IN") MoneyFlow.IN else MoneyFlow.OUT
            else -> MoneyFlow.OUT
        }
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface PlannedUpcomingModule {
    @Binds @IntoSet fun planned(source: PlannedUpcoming): UpcomingSource
}
