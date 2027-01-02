package com.darsh.expensetracker.feature.planning.data

import com.darsh.expensetracker.core.common.AppDay
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingPay
import com.darsh.expensetracker.core.common.UpcomingSource
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.feature.planning.domain.Planner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The next 30 days (spec 6.4): card payments, subscriptions, SIPs, recurring entries and planned entries (spec 21.1). Each feature works out its
 * own dates, so the rules live in one place. Worked out again whenever one of their tables changes.
 */
@Singleton
class UpcomingRepository @Inject constructor(
    private val db: AppDatabase,
    private val sources: Set<@JvmSuppressWildcards UpcomingSource>,
) {
    suspend fun list(today: LocalDate): List<Upcoming> {
        val (from, to) = Planner.window(today)
        return UpcomingPay.firstOnly(Planner.sorted(sources.flatMap { it.upcoming(from, to) }))
    }

    fun observe(today: () -> LocalDate = { LocalDate.now() }): Flow<List<Upcoming>> =
        combine(db.invalidationTracker.createFlow(*TABLES), AppDay.days(today)) { _, day -> list(day) }

    companion object {
        val TABLES = arrayOf(
            "transactions", "accounts", "credit_cards", "subscriptions", "sips", "sip_versions", "sip_version_funds", "recurring_rules",
        )
    }
}
