package com.darsh.expensetracker.feature.planning.data

import com.darsh.expensetracker.core.database.dao.NwAccountRow
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import androidx.room.withTransaction
import com.darsh.expensetracker.core.common.DailyTask
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.ReminderChannel
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.dao.ReportCategoryRow
import com.darsh.expensetracker.core.database.dao.ReportEntryRow
import com.darsh.expensetracker.core.database.entity.BudgetAlertEntity
import com.darsh.expensetracker.core.database.entity.BudgetEntity
import com.darsh.expensetracker.feature.planning.domain.BudgetLimit
import com.darsh.expensetracker.feature.planning.domain.BudgetStatus
import com.darsh.expensetracker.feature.planning.domain.Budgets
import com.darsh.expensetracker.feature.planning.domain.SpendEntry
import com.darsh.expensetracker.feature.planning.domain.SpendAccount
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Everything the Budgets section shows for one month. */
data class BudgetMonth(
    val month: YearMonth,
    val statuses: List<BudgetStatus>,
    val categories: List<ReportCategoryRow>,
    val entries: List<ReportEntryRow>,
)

/** Budgets and their alerts (spec 6.1). Spending follows the Home and Reports rules. */
@Singleton
class BudgetRepository @Inject constructor(private val db: AppDatabase) {
    private val dao get() = db.planningDao()
    private val reports get() = db.reportDao()

    private fun entriesIn(month: YearMonth) = reports.observeBetween(com.darsh.expensetracker.core.common.PayMonth.start(month).toString(), com.darsh.expensetracker.core.common.PayMonth.end(month).toString())

    /**
     * One month's budgets. With carry-over (spec 14.2) it also reads the past months the carry reaches back to,
     * so a later refund for last month's spending changes this month's carry too.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeMonth(month: YearMonth): Flow<BudgetMonth> =
        // Months may start on payday (spec 18.1).
        combine(dao.observeBudgets(), com.darsh.expensetracker.core.common.PayMonth.day) { rows, day -> rows to day }.flatMapLatest { (rows, day) ->
            val start = Budgets.carryStart(month, rows.map { it.toLimit() })
            val from = com.darsh.expensetracker.core.common.PayMonth.start(start, day).toString()
            combine(reports.observeBetween(from, com.darsh.expensetracker.core.common.PayMonth.end(month, day).toString()), reports.observeCategories()) { all, cats ->
                val live = cats.filter { !it.isDeleted }.map { it.id }.toSet()
                val limits = rows.filter { it.categoryId == null || it.categoryId in live }.map { it.toLimit() }
                val byMonth = all.groupBy { com.darsh.expensetracker.core.common.PayMonth.of(LocalDate.parse(it.reportDate), day) }
                val entries = byMonth[month].orEmpty()
                val earlier = byMonth.filterKeys { it < month }.mapValues { (_, list) -> list.map { e -> e.toSpend() } }
                BudgetMonth(month, Budgets.statuses(month, limits, entries.map { it.toSpend() }, earlier), cats, entries)
            }
        }

    /** Accounts with their live balance and whether they count in net worth, for safe to spend (spec 6.3). */
    fun observeSpendAccounts(): Flow<List<SpendAccount>> =
        combine(db.accountDao().observeWithBalances(), reports.observeNwAccounts()) { balances, nw -> spendAccounts(balances, nw) }

    /**
     * Every account with its balance, and the same as [observeSpendAccounts], from one read of the balances
     * (spec 9.5: the widget needs both, and the balances are the slow part).
     */
    suspend fun balancesAndSpendAccounts(): Pair<List<AccountWithBalance>, List<SpendAccount>> {
        val balances = db.accountDao().observeWithBalancesOnce()
        return balances to spendAccounts(balances, reports.observeNwAccounts().first())
    }

    private fun spendAccounts(balances: List<AccountWithBalance>, nw: List<NwAccountRow>): List<SpendAccount> {
        val included = nw.associate { it.id to it.includeInNetWorth }
        return balances.filter { !it.isArchived || it.balancePaise != 0L }.map { SpendAccount(it.id, it.type, it.balancePaise, included[it.id] ?: true, it.name) }
    }

    fun observeAccountNames(): Flow<Map<String, String>> = db.accountDao().observeWithBalances().map { list -> list.associate { it.id to it.name } }

    /** Changes when this month's spending changes, so alerts can be checked right after an entry is saved. */
    fun observeSpendingSignal(month: YearMonth): Flow<Long> =
        entriesIn(month).map { list -> Budgets.spentByCategory(list.map { it.toSpend() }).values.sum() + list.size }.distinctUntilChanged()

    /**
     * Sets a budget's limit from [month] on. A limit already set for this month is changed in place; otherwise a new
     * row starts this month, so past months keep their old limit. [alertPoints] null keeps the budget's points
     * (80% and 100% for a new budget); a list replaces them on every row of the budget (spec 10.6). [carryOver] null
     * keeps the budget's carry-over setting; true or false sets it from [month] on, so past months aren't changed (spec 14.2).
     */
    suspend fun save(
        categoryId: String?,
        amountPaise: Long,
        month: YearMonth,
        now: Long = System.currentTimeMillis(),
        alertPoints: List<Int>? = null,
        carryOver: Boolean? = null,
    ) {
        val exists = dao.budgets().any { it.categoryId == categoryId }
        val before = if (exists) alertPoints(categoryId) else alertPoints.orEmpty()
        db.withTransaction { saveRows(categoryId, amountPaise, month, now, alertPoints, carryOver) }
        val added = alertPoints.orEmpty() - before.toSet()
        if (added.isNotEmpty()) markPassedPoints(categoryId, month, now, added)
    }

    private suspend fun saveRows(categoryId: String?, amountPaise: Long, month: YearMonth, now: Long, alertPoints: List<Int>?, carryOver: Boolean? = null) {
        val key = Budgets.monthKey(month)
        val rows = dao.budgets().filter { it.categoryId == categoryId }
        val points = alertPoints?.let(Budgets::encodePoints) ?: rows.maxByOrNull { it.effectiveFrom }?.alertPoints ?: Budgets.encodePoints(Budgets.DEFAULT_POINTS)
        // Carry-over follows the row in force this month unless it's being set (spec 14.2).
        val current = rows.filter { it.effectiveFrom <= key }.maxByOrNull { it.effectiveFrom }
        val carry = carryOver?.let { if (it) 1 else 0 } ?: current?.carryOver ?: 0
        val same = rows.firstOrNull { it.effectiveFrom == key }
        dao.upsertBudget(
            same?.copy(amountPaise = amountPaise, alertPoints = points, carryOver = carry, updatedAt = now, syncStatus = "PENDING")
                ?: BudgetEntity(UUID.randomUUID().toString(), createdAt = now, updatedAt = now, categoryId = categoryId, amountPaise = amountPaise, effectiveFrom = key, alertPoints = points, carryOver = carry),
        )
        // Every row of the budget carries the same points, so an older month's row never disagrees.
        rows.filter { it.effectiveFrom != key && it.alertPoints != points }
            .forEach { dao.upsertBudget(it.copy(alertPoints = points, updatedAt = now, syncStatus = "PENDING")) }
    }

    /**
     * Newly turned on [points] already passed this month count as sent, without a notification, so turning on 50% at
     * 70% doesn't send an old alert (spec 10.6). Points still ahead fire as normal.
     */
    private suspend fun markPassedPoints(categoryId: String?, month: YearMonth, now: Long, points: Collection<Int>) {
        val status = observeMonth(month).first().statuses.firstOrNull { it.categoryId == categoryId } ?: return
        Budgets.reached(status, points).forEach { level ->
            dao.insertAlert(
                BudgetAlertEntity(UUID.randomUUID().toString(), createdAt = now, updatedAt = now, budgetId = status.budgetId, month = Budgets.monthKey(month), level = level, sentAt = now),
            )
        }
    }

    /** The points a budget warns at (spec 10.6). */
    suspend fun alertPoints(categoryId: String?): List<Int> =
        dao.budgets().filter { it.categoryId == categoryId }.maxByOrNull { it.effectiveFrom }?.let { Budgets.decodePoints(it.alertPoints) }
            ?: Budgets.DEFAULT_POINTS

    suspend fun delete(categoryId: String?, now: Long = System.currentTimeMillis()) = dao.deleteBudget(categoryId, now)

    /**
     * Moves a budget to another category (Darsh, 11 Dec 2026): the new one gets the limit, the old one is removed.
     * Its alert points go with it (spec 10.6).
     */
    suspend fun move(
        from: String?,
        to: String?,
        amountPaise: Long,
        month: YearMonth,
        now: Long = System.currentTimeMillis(),
        alertPoints: List<Int>? = null,
        carryOver: Boolean? = null,
    ) {
        val points = alertPoints ?: alertPoints(from)
        db.withTransaction {
            dao.deleteBudget(from, now)
            saveRows(to, amountPaise, month, now, points, carryOver)
        }
    }

    /** Sends each budget's alerts (its own points, spec 10.6) at most once a month (spec 6.1). Safe to run as often as you like. */
    suspend fun checkAlerts(today: LocalDate, now: Long = System.currentTimeMillis()): List<Notice> {
        val month = com.darsh.expensetracker.core.common.PayMonth.of(today)
        val view = observeMonth(month).first()
        return db.withTransaction {
            dao.deleteBudgetsOfDeletedCategories(now)
            val categoryOf = dao.budgets().associate { it.id to it.categoryId }
            val sent = dao.alertsIn(Budgets.monthKey(month)).map { categoryOf[it.budgetId] to it.level }.toSet()
            val names = view.categories.associate<ReportCategoryRow, String?, String> { it.id to it.name } + (null to ALL_NAME)
            Budgets.alertsToSend(view.statuses, sent, names).mapNotNull { (alert, levels) ->
                val saved = levels.map { level ->
                    dao.insertAlert(
                        BudgetAlertEntity(UUID.randomUUID().toString(), createdAt = now, updatedAt = now, budgetId = alert.budgetId, month = Budgets.monthKey(month), level = level, sentAt = now),
                    )
                }
                if (saved.all { it == -1L }) null
                else Notice(ReminderChannel.BUDGETS, (names[alert.categoryId] ?: ALL_NAME) + " budget", alert.text, "$ROUTE:${alert.categoryId ?: ALL}")
            }
        }
    }

    companion object {
        const val ALL_NAME = "All spending"
        /** Notifications open the budget's entries: "budget:<category id>" or "budget:all". */
        const val ROUTE = "budget"
        const val ALL = "all"
    }
}

private fun BudgetEntity.toLimit() = BudgetLimit(id, categoryId, amountPaise, effectiveFrom, Budgets.decodePoints(alertPoints), carryOver == 1)

internal fun ReportEntryRow.toSpend() = SpendEntry(type, mySharePaise, refundOfId, categoryId)

/** The 9 AM job checks budgets too, in case an entry was added by a recurring rule or a subscription. */
class BudgetJob @Inject constructor(private val repo: BudgetRepository) : DailyTask {
    override suspend fun run(now: Long, zone: ZoneId): List<Notice> =
        repo.checkAlerts(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), now)
}

@Module
@InstallIn(SingletonComponent::class)
interface BudgetJobModule {
    @Binds @IntoSet fun task(job: BudgetJob): DailyTask
}
