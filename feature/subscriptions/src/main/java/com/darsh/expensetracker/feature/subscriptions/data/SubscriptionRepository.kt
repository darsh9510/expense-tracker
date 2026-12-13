package com.darsh.expensetracker.feature.subscriptions.data

import androidx.room.withTransaction
import com.darsh.expensetracker.core.common.DailyTask
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.PlannedReminder
import com.darsh.expensetracker.core.common.ReminderChannel
import com.darsh.expensetracker.core.common.ReminderSource
import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingKind
import com.darsh.expensetracker.core.common.UpcomingSource
import com.darsh.expensetracker.core.common.Reminders
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.dao.SubscriptionPayment
import com.darsh.expensetracker.core.database.entity.SubscriptionEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.subscriptions.domain.BillingCycle
import com.darsh.expensetracker.feature.subscriptions.domain.SubscriptionReminders
import com.darsh.expensetracker.feature.subscriptions.domain.Subscriptions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Where subscriptions are read and saved, and where renewals are added (spec 4.4). */
@Singleton
class SubscriptionRepository @Inject constructor(private val db: AppDatabase) {
    private val dao get() = db.subscriptionDao()

    fun observeAll(): Flow<List<SubscriptionEntity>> = dao.observeAll()

    fun observePayments(id: String): Flow<List<SubscriptionPayment>> = dao.observePayments(id)

    suspend fun get(id: String): SubscriptionEntity? = dao.get(id)

    /** Accounts to charge it to, archived ones left out. */
    fun observeAccounts() = db.accountDao().observeWithBalances()

    /** Expense categories and subcategories that aren't archived. */
    fun observeCategories() = db.categoryDao().observeAll()

    /** Saves a new subscription ([id] null) or changes one. Past payments keep their amounts. Returns its id. */
    suspend fun save(id: String?, f: Subscriptions.Form, valid: Subscriptions.Check.Valid, now: Long = System.currentTimeMillis()): String {
        val old = id?.let { dao.get(it) }
        val remind = f.remindDays ?: REMINDER_OFF
        val row = old?.copy(
            name = valid.name, amountPaise = valid.amountPaise, billingCycle = f.cycle.name, nextDueDate = f.nextDue,
            accountId = f.accountId!!, categoryId = f.categoryId, subcategoryId = f.subcategoryId, autoCreate = f.autoCreate,
            reminderDaysBefore = remind, note = valid.note, updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: SubscriptionEntity(
            id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now,
            name = valid.name, amountPaise = valid.amountPaise, billingCycle = f.cycle.name, nextDueDate = f.nextDue,
            accountId = f.accountId!!, categoryId = f.categoryId, subcategoryId = f.subcategoryId, autoCreate = f.autoCreate,
            reminderDaysBefore = remind, isActive = true, note = valid.note,
        )
        dao.upsert(row)
        return row.id
    }

    /** Cancelled subscriptions stay, with their payments, and can be restarted. */
    suspend fun setActive(id: String, active: Boolean, now: Long = System.currentTimeMillis()) {
        val s = dao.get(id) ?: return
        dao.upsert(s.copy(isActive = active, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /**
     * Adds every renewal that is due, for subscriptions set to add themselves (spec 4.4). One entry per renewal date,
     * never two for the same date, then the next renewal moves forward. Returns what was added.
     */
    suspend fun addDue(today: LocalDate, now: Long = System.currentTimeMillis()): List<Notice> = db.withTransaction {
        val liveAccounts = db.accountDao().observeWithBalancesOnce().filter { !it.isArchived }.map { it.id }.toSet()
        val notices = mutableListOf<Notice>()
        dao.all().filter { it.isActive && it.autoCreate && it.accountId in liveAccounts }.forEach { s ->
            val due = LocalDate.parse(s.nextDueDate)
            if (due > today) return@forEach
            val cycle = BillingCycle.from(s.billingCycle)
            val origin = dao.firstPaymentDate(s.id)?.let(LocalDate::parse)
            val dates = Subscriptions.dueDates(due, cycle, origin, today)
            dates.forEach { date ->
                if (dao.paymentsOn(s.id, date.toString()) == 0) {
                    db.transactionDao().upsert(payment(s, date, now))
                    notices += Notice(ReminderChannel.SUBSCRIPTIONS, s.name, Money.formatList(s.amountPaise) + " added", "$ROUTE:${s.id}")
                }
            }
            val next = Subscriptions.nextAfterAll(due, cycle, origin, dates)
            dao.upsert(s.copy(nextDueDate = next.toString(), updatedAt = now, syncStatus = SyncStatus.PENDING))
        }
        notices
    }

    /** You added a renewal by hand from its reminder: link the entry and move the next renewal on (spec 4.4). */
    suspend fun markPaid(id: String, transactionId: String, date: LocalDate, now: Long = System.currentTimeMillis()) = db.withTransaction {
        val s = dao.get(id) ?: return@withTransaction
        dao.link(transactionId, id, now)
        val due = LocalDate.parse(s.nextDueDate)
        if (date < due) return@withTransaction
        val cycle = BillingCycle.from(s.billingCycle)
        val origin = dao.firstPaymentDate(id)?.let(LocalDate::parse)
        var next = Subscriptions.nextAfter(due, cycle, origin)
        while (next <= date) next = Subscriptions.nextAfter(next, cycle, origin)
        dao.upsert(s.copy(nextDueDate = next.toString(), updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /**
     * Renewal-day reminders for subscriptions you add by hand (spec 4.4), and the reminder
     * before renewing for any subscription that asks for one (spec 4.5). Cancelled ones get none.
     */
    suspend fun planned(today: LocalDate, zone: ZoneId): List<PlannedReminder> =
        dao.all().filter { it.isActive }.flatMap { s ->
            val due = LocalDate.parse(s.nextDueDate)
            val before = SubscriptionReminders.plan(
                s.id, s.name, s.amountPaise, BillingCycle.from(s.billingCycle), due,
                s.reminderDaysBefore.takeIf { it >= 0 }, today, zone, "$ROUTE:${s.id}",
            )
            val renewal = if (s.autoCreate) null else PlannedReminder(
                KIND, "${s.id}:renewal", Reminders.fireAt(due, zone),
                Notice(ReminderChannel.SUBSCRIPTIONS, s.name, "Renews today: " + Money.formatList(s.amountPaise) + ". Tap to add it.", "$ROUTE_PAY:${s.id}"),
            )
            listOfNotNull(before, renewal)
        }

    /** Each renewal of an active subscription between two days (spec 6.4). */
    suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming> {
      val firsts = dao.firstPaymentDates().associate { it.id to it.date }
      return dao.all().filter { it.isActive }.flatMap { s ->
        val cycle = BillingCycle.from(s.billingCycle)
        val origin = firsts[s.id]?.let(LocalDate::parse)
        val out = mutableListOf<Upcoming>()
        var d = LocalDate.parse(s.nextDueDate)
        while (d <= to && out.size < 60) {
            if (d >= from) out += Upcoming(UpcomingKind.SUBSCRIPTION, s.id, s.name, d, s.amountPaise, MoneyFlow.OUT, s.accountId, "Subscription", "$ROUTE:${s.id}", payRoute = "$ROUTE_PAY:${s.id}")
            d = Subscriptions.nextAfter(d, cycle, origin)
        }
        out
      }
    }

    private fun payment(s: SubscriptionEntity, date: LocalDate, now: Long) = TransactionEntity(
        id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, type = "EXPENSE",
        amountPaise = s.amountPaise, mySharePaise = s.amountPaise, date = date.toString(), time = null,
        accountId = s.accountId, toAccountId = null, categoryId = s.categoryId, subcategoryId = s.subcategoryId, note = s.name,
        direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
        subscriptionId = s.id, incomeSourceId = null, sipId = null,
    )

    companion object {
        const val KIND = "SUBSCRIPTION"
        /** `reminder_days_before` below 0 means no reminder before the renewal (spec 4.5). */
        const val REMINDER_OFF = -1
        /** App screens a notification opens: the subscription, or a new entry filled in from it. */
        const val ROUTE = "subscription"
        const val ROUTE_PAY = "sub_pay"
    }
}

/** Adds due renewals at the 9 AM job, and reminds about the ones you add by hand. */
class SubscriptionJobs @Inject constructor(private val repo: SubscriptionRepository) : DailyTask, ReminderSource, UpcomingSource {
    override suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming> = repo.upcoming(from, to)
    override suspend fun run(now: Long, zone: ZoneId): List<Notice> = repo.addDue(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), now)
    override suspend fun planned(now: Long, zone: ZoneId): List<PlannedReminder> = repo.planned(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), zone)
}

@Module
@InstallIn(SingletonComponent::class)
interface SubscriptionJobsModule {
    @Binds @IntoSet fun task(jobs: SubscriptionJobs): DailyTask
    @Binds @IntoSet fun reminders(jobs: SubscriptionJobs): ReminderSource
    @Binds @IntoSet fun upcoming(jobs: SubscriptionJobs): UpcomingSource
}
