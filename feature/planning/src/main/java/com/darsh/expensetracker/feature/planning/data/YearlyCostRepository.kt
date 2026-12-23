package com.darsh.expensetracker.feature.planning.data

import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.planning.domain.YearlyCost
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Yearly costs are the subscriptions with the Yearly cycle that are still running (spec 18.2). */
@Singleton
class YearlyCostRepository @Inject constructor(private val db: AppDatabase) {
    fun observe(): Flow<List<YearlyCost>> = db.subscriptionDao().observeAll().map { list ->
        list.filter { it.isActive && it.billingCycle == YEARLY }
            .mapNotNull { s -> runCatching { YearlyCost(s.id, s.name, s.amountPaise, LocalDate.parse(s.nextDueDate)) }.getOrNull() }
            .sortedBy { it.nextDate }
    }

    private companion object {
        const val YEARLY = "YEARLY"
    }
}
