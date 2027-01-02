package com.darsh.expensetracker.feature.reports.data

import com.darsh.expensetracker.core.common.DailyTask
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.database.dao.ReportDao
import com.darsh.expensetracker.core.database.entity.NetWorthSnapshotEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.reports.domain.NetWorth
import com.darsh.expensetracker.feature.reports.domain.NetWorthMath
import com.darsh.expensetracker.feature.reports.domain.NwHolding
import com.darsh.expensetracker.feature.reports.domain.NwNav
import com.darsh.expensetracker.feature.reports.domain.NwAccount
import com.darsh.expensetracker.feature.reports.domain.NwLine
import com.darsh.expensetracker.feature.reports.domain.NwMove
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Net worth now and at each month end (spec 5.7). Month ends are also saved to `net_worth_snapshots`. */
@Singleton
class NetWorthRepository @Inject constructor(private val dao: ReportDao) {

    /** The last 12 month ends, oldest first, the current month as of now. Worked out from entries
     * up to today, so always correct; planned ones wait for their date (spec 21.1). */
    fun observeHistory(today: LocalDate = LocalDate.now()): Flow<List<Pair<YearMonth, NetWorth>>> =
        combine(dao.observeNwAccounts(), dao.observeNwMoves(today.toString()), dao.observeNwLines(today.toString()), dao.observeNwHoldings(), dao.observeNwNavs()) { a, m, l, h, n ->
            NetWorthMath.history(
                today, a.map { it.toAccount() }, m.map { it.toMove() }, l.map { it.toLine() },
                holdings = h.map { NwHolding(it.accountId, it.fundId, it.kind == "SELL", LocalDate.parse(it.date), it.unitsX10000, it.amountPaise) },
                navs = n.map { NwNav(it.fundId, LocalDate.parse(it.date), it.navX10000) },
            )
        }

    /**
     * Saves every finished month end as a snapshot, and updates a saved one when entries in or before its month
     * changed since. Run by the 9 AM job (D-17) and when the screen opens, so past months fill in on day one.
     */
    suspend fun refreshSnapshots(today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()) {
        val saved = dao.snapshots().associateBy { it.month }
        val current = YearMonth.from(today)
        observeHistory(today).first().filter { (m, _) -> m.isBefore(current) }.forEach { (m, nw) ->
            val old = saved[m.toString()]
            val fresh = NetWorthSnapshotEntity(
                id = old?.id ?: UUID.randomUUID().toString(), createdAt = old?.createdAt ?: now, updatedAt = now,
                syncStatus = SyncStatus.PENDING, month = m.toString(),
                cashAndBankPaise = nw.cashAndBankPaise, investmentsPaise = nw.investmentsPaise, cardDuesPaise = nw.cardDuesPaise,
                owedToYouPaise = nw.owedToYouPaise, youOwePaise = nw.youOwePaise, netWorthPaise = nw.totalPaise,
            )
            if (old == null || old.copy(updatedAt = now, syncStatus = SyncStatus.PENDING) != fresh) dao.upsertSnapshot(fresh)
        }
    }
}

/** Keeps the month-end snapshots up to date each morning. */
class NetWorthJob @Inject constructor(private val netWorth: NetWorthRepository) : DailyTask {
    override suspend fun run(now: Long, zone: ZoneId): List<Notice> {
        netWorth.refreshSnapshots(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), now)
        return emptyList()
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface NetWorthJobModule {
    @Binds @IntoSet fun task(job: NetWorthJob): DailyTask
}

private fun com.darsh.expensetracker.core.database.dao.NwAccountRow.toAccount() =
    NwAccount(id, type, openingBalancePaise, LocalDate.parse(openingDate), includeInNetWorth)

private fun com.darsh.expensetracker.core.database.dao.NwMoveRow.toMove() =
    NwMove(accountId, toAccountId, type, direction, amountPaise, LocalDate.parse(date))

private fun com.darsh.expensetracker.core.database.dao.NwLineRow.toLine() = NwLine(personId, amountPaise, LocalDate.parse(date))
