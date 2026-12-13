package com.darsh.expensetracker.feature.investments.data

import com.darsh.expensetracker.core.database.accounts.moveOpeningDate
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
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.FundEntity
import com.darsh.expensetracker.core.database.entity.FundTransactionEntity
import com.darsh.expensetracker.core.database.entity.SipEntity
import com.darsh.expensetracker.core.database.entity.SipVersionEntity
import com.darsh.expensetracker.core.database.entity.SipVersionFundEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.investments.domain.AmfiScheme
import com.darsh.expensetracker.feature.investments.domain.FundMath
import com.darsh.expensetracker.feature.investments.domain.FundShare
import com.darsh.expensetracker.feature.investments.domain.SipVersion
import com.darsh.expensetracker.feature.investments.domain.Sips
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A fund with what you hold and what it's worth. [valuePaise] uses the newest NAV, or what you put in when there is none yet. */
data class FundView(
    val fund: FundEntity,
    val unitsX10000: Long,
    val investedPaise: Long,
    val navX10000: Long?,
    val navDate: LocalDate?,
) {
    val valuePaise: Long get() = navX10000?.let { FundMath.value(unitsX10000, it) } ?: investedPaise
    val gainPaise: Long get() = valuePaise - investedPaise
    val gainTenths: Long? get() = if (navX10000 == null) null else FundMath.gainTenths(investedPaise, valuePaise)
}

/** A SIP with its versions, newest last (spec 6.6). */
data class SipView(val sip: SipEntity, val versions: List<SipVersion>) {
    val current: SipVersion? get() = versions.lastOrNull()
}

/** What the SIP form saves. [changeFrom] is when a new amount or split starts (spec 6.6). */
data class SipInput(
    val name: String,
    val dayOfMonth: Int,
    val accountId: String,
    val mode: String,
    val totalPaise: Long,
    val split: List<FundShare>,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val changeFrom: LocalDate? = null,
    val changeNote: String? = null,
)

/** Mutual funds and SIPs (specs 6.5 and 6.6). Instalments are transfers from your bank to the fund's investment account. */
@Singleton
class InvestmentRepository @Inject constructor(private val db: AppDatabase) {
    private val dao get() = db.investmentDao()

    fun observeFunds(): Flow<List<FundView>> =
        combine(dao.observeFunds(), dao.observeHoldings(), dao.observeLatestNavs()) { funds, holdings, navs ->
            val h = holdings.associateBy { it.fundId }
            val n = navs.associateBy { it.fundId }
            funds.map { f ->
                FundView(f, h[f.id]?.unitsX10000 ?: 0, h[f.id]?.investedPaise ?: 0, n[f.id]?.navX10000, n[f.id]?.navDate?.let(LocalDate::parse))
            }
        }

    fun observeSips(): Flow<List<SipView>> =
        combine(dao.observeSips(), dao.observeVersions(), dao.observeVersionFunds()) { sips, versions, shares ->
            val byVersion = shares.groupBy { it.sipVersionId }
            val bySip = versions.groupBy { it.sipId }
            sips.map { s -> SipView(s, bySip[s.id].orEmpty().map { it.toDomain(byVersion[it.id].orEmpty()) }.sortedBy { it.effectiveFrom }) }
        }

    fun observeAccounts(): Flow<List<AccountWithBalance>> = db.accountDao().observeWithBalances()

    /** "Count it from" (spec 10.1): moves the accounts' opening dates back to [date]. */
    suspend fun moveOpeningDate(accountIds: List<String>, date: String) = db.accountDao().moveOpeningDate(accountIds, date)

    fun observeFundTransactions(fundId: String) = dao.observeFundTransactions(fundId)

    // ----- Funds -----

    /**
     * Adds a fund from the AMFI list, in an investment account. Units you already own can be entered with the money
     * you put in, from your statement; they are recorded as one purchase on [heldSince] with no payment entry.
     */
    suspend fun addFund(
        scheme: AmfiScheme, accountId: String?, isElss: Boolean, heldUnitsX10000: Long?, heldInvestedPaise: Long?,
        heldSince: LocalDate, now: Long = System.currentTimeMillis(),
    ): String = db.withTransaction {
        val existing = dao.fundByCode(scheme.code)
        val fund = FundEntity(
            id = existing?.id ?: UUID.randomUUID().toString(), createdAt = existing?.createdAt ?: now, updatedAt = now,
            amfiCode = scheme.code, name = scheme.name, fundHouse = scheme.fundHouse, isElss = isElss, accountId = accountId,
        )
        dao.upsertFund(fund)
        scheme.navX10000?.let { nav -> scheme.navDate?.let { saveNav(fund.id, it, nav, now) } }
        if (heldUnitsX10000 != null && heldUnitsX10000 > 0 && heldInvestedPaise != null && heldInvestedPaise > 0) {
            dao.upsertFundTransaction(
                FundTransactionEntity(
                    UUID.randomUUID().toString(), createdAt = now, updatedAt = now, fundId = fund.id, transactionId = null, sipId = null,
                    kind = BUY, date = heldSince.toString(), amountPaise = heldInvestedPaise, unitsX10000 = heldUnitsX10000,
                    navX10000 = heldInvestedPaise * 1_000_000L / heldUnitsX10000,
                ),
            )
        }
        fund.id
    }

    suspend fun updateFund(fundId: String, accountId: String?, isElss: Boolean, now: Long = System.currentTimeMillis()) {
        val f = dao.fund(fundId) ?: return
        dao.upsertFund(f.copy(accountId = accountId, isElss = isElss, updatedAt = now, syncStatus = "PENDING"))
    }

    /** A one-off purchase (spec 6.5): a transfer into the fund's account, and the units bought. */
    suspend fun buy(fundId: String, amountPaise: Long, date: LocalDate, fromAccountId: String, now: Long = System.currentTimeMillis()) =
        db.withTransaction {
            val f = dao.fund(fundId) ?: return@withTransaction
            val tx = transfer(fromAccountId, f.accountId, amountPaise, date, "Bought " + f.name, sipId = null, now = now)
            db.transactionDao().upsert(tx)
            purchase(f.id, tx.id, null, amountPaise, date, now)
        }

    /** Changes a purchase's units to match your statement. The NAV used is worked out from them. */
    suspend fun setUnits(fundTransactionId: String, unitsX10000: Long, now: Long = System.currentTimeMillis()) {
        val row = dao.fundTransaction(fundTransactionId) ?: return
        if (unitsX10000 <= 0) return
        dao.upsertFundTransaction(row.copy(unitsX10000 = unitsX10000, navX10000 = row.amountPaise * 1_000_000L / unitsX10000, updatedAt = now, syncStatus = "PENDING"))
    }

    /** Saves one day's NAV for a fund (kept only for your funds, spec 6.7). */
    suspend fun saveNav(fundId: String, date: LocalDate, navX10000: Long, now: Long = System.currentTimeMillis()) {
        val old = dao.navRow(fundId, date.toString())
        if (old != null && old.navX10000 == navX10000 && !old.isDeleted) return
        dao.upsertNav(
            com.darsh.expensetracker.core.database.entity.NavHistoryEntity(
                id = old?.id ?: UUID.randomUUID().toString(), createdAt = old?.createdAt ?: now, updatedAt = now,
                fundId = fundId, navDate = date.toString(), navX10000 = navX10000,
            ),
        )
    }

    /** Fills in units of purchases that were waiting for their day's NAV. Returns how many were filled. */
    suspend fun fillPendingUnits(now: Long = System.currentTimeMillis()): Int = db.withTransaction {
        var filled = 0
        dao.pendingUnits().forEach { row ->
            val nav = dao.navOn(row.fundId, row.date) ?: return@forEach
            dao.upsertFundTransaction(row.copy(unitsX10000 = FundMath.units(row.amountPaise, nav), navX10000 = nav, updatedAt = now, syncStatus = "PENDING"))
            filled++
        }
        filled
    }

    // ----- SIPs -----

    suspend fun sip(id: String): SipView? {
        val s = dao.sip(id) ?: return null
        return SipView(s, dao.versions(id).map { it.toDomain(dao.versionFunds(it.id)) })
    }

    /**
     * Adds a SIP, or changes one. A change of amount or split adds a version from [SipInput.changeFrom]
     * (a version already starting that day is replaced); other changes don't (spec 6.6).
     * The money goes to the investment account of the SIP's first fund.
     */
    suspend fun saveSip(id: String?, input: SipInput, today: LocalDate, now: Long = System.currentTimeMillis()): String = db.withTransaction {
        val old = id?.let { dao.sip(it) }
        val firstFund = input.split.firstOrNull()?.let { dao.fund(it.fundId) }
        val nextDate = when {
            old == null -> Sips.firstOnOrAfter(input.startDate, input.dayOfMonth)
            old.dayOfMonth != input.dayOfMonth -> Sips.firstOnOrAfter(maxOf(today, LocalDate.parse(old.nextDate).withDayOfMonth(1)), input.dayOfMonth)
            else -> LocalDate.parse(old.nextDate)
        }
        val sip = SipEntity(
            id = old?.id ?: UUID.randomUUID().toString(), createdAt = old?.createdAt ?: now, updatedAt = now,
            name = input.name.trim(), dayOfMonth = input.dayOfMonth, accountId = input.accountId,
            investmentAccountId = firstFund?.accountId, mode = input.mode, startDate = (old?.startDate ?: input.startDate.toString()),
            endDate = input.endDate?.toString(), nextDate = nextDate.toString(), status = old?.status ?: Sips.ACTIVE,
        )
        dao.upsertSip(sip)
        val versions = dao.versions(sip.id)
        val current = versions.lastOrNull()?.let { it.toDomain(dao.versionFunds(it.id)) }
        if (Sips.changesVersion(current, input.totalPaise, input.split)) {
            val from = if (old == null) input.startDate else (input.changeFrom ?: nextDate)
            val same = versions.firstOrNull { it.effectiveFrom == from.toString() }
            val version = SipVersionEntity(
                id = same?.id ?: UUID.randomUUID().toString(), createdAt = same?.createdAt ?: now, updatedAt = now,
                sipId = sip.id, effectiveFrom = from.toString(), totalAmountPaise = input.totalPaise, note = input.changeNote?.trim()?.ifEmpty { null },
            )
            dao.upsertVersion(version)
            if (same != null) dao.deleteVersionFunds(same.id, now)
            input.split.forEach { share ->
                dao.upsertVersionFund(
                    SipVersionFundEntity(UUID.randomUUID().toString(), createdAt = now, updatedAt = now, sipVersionId = version.id, fundId = share.fundId, amountPaise = share.amountPaise),
                )
            }
        }
        sip.id
    }

    /** Pause, resume or stop (spec 6.5). Resuming starts from the next debit date, so paused months aren't made. */
    suspend fun setStatus(id: String, status: String, today: LocalDate, now: Long = System.currentTimeMillis()) {
        val s = dao.sip(id) ?: return
        val next = if (status == Sips.ACTIVE && s.status != Sips.ACTIVE) Sips.firstOnOrAfter(today, s.dayOfMonth).toString() else s.nextDate
        dao.upsertSip(s.copy(status = status, nextDate = next, updatedAt = now, syncStatus = "PENDING"))
    }

    /**
     * Paid on Coming up (spec 14.3): records the instalment due on [due], dated [due] or today when paying early, and
     * moves the SIP on to next month's. Never two for the same month. Returns the new entry's id, or null if none.
     */
    suspend fun payDue(sipId: String, due: LocalDate, today: LocalDate, now: Long = System.currentTimeMillis()): String? = db.withTransaction {
        val s = dao.sip(sipId) ?: return@withTransaction null
        if (LocalDate.parse(s.nextDate) > due) return@withTransaction null // already paid
        val date = com.darsh.expensetracker.core.common.UpcomingPay.paidOn(due, today)
        // The SIP moves on after paying, so a second tap finds it already paid; a date with an instalment is never paid twice.
        if (dao.instalmentCount(sipId, date.toString()) > 0 || dao.instalmentCount(sipId, due.toString()) > 0) return@withTransaction null
        val id = makeInstalment(s, date, now) ?: return@withTransaction null
        val next = Sips.next(due, s.dayOfMonth)
        val ended = s.endDate?.let { next > LocalDate.parse(it) } == true
        val fresh = dao.sip(sipId) ?: return@withTransaction id
        if (LocalDate.parse(fresh.nextDate) <= due) {
            dao.upsertSip(fresh.copy(nextDate = next.toString(), status = if (ended) Sips.STOPPED else fresh.status, updatedAt = now, syncStatus = "PENDING"))
        }
        id
    }

    /** The transfer and units bought for one instalment on [date]. Returns the entry's id, or null without a plan for that date. */
    private suspend fun makeInstalment(s: SipEntity, date: LocalDate, now: Long): String? {
        val version = Sips.versionOn(date, dao.versions(s.id).map { it.toDomain(dao.versionFunds(it.id)) }) ?: return null
        val tx = transfer(s.accountId, s.investmentAccountId, version.totalPaise, date, s.name, sipId = s.id, now = now)
        db.transactionDao().upsert(tx)
        version.split.forEach { purchase(it.fundId, tx.id, s.id, it.amountPaise, date, now) }
        return tx.id
    }

    /** Makes the instalment due on [date]: a transfer, and the units bought per fund. Never twice for one date. */
    suspend fun recordInstalment(sipId: String, date: LocalDate, now: Long = System.currentTimeMillis()): Boolean = db.withTransaction {
        val s = dao.sip(sipId) ?: return@withTransaction false
        if (dao.instalmentCount(sipId, date.toString()) > 0) return@withTransaction false
        val version = Sips.versionOn(date, dao.versions(sipId).map { it.toDomain(dao.versionFunds(it.id)) }) ?: return@withTransaction false
        val tx = transfer(s.accountId, s.investmentAccountId, version.totalPaise, date, s.name, sipId = s.id, now = now)
        db.transactionDao().upsert(tx)
        version.split.forEach { purchase(it.fundId, tx.id, s.id, it.amountPaise, date, now) }
        val next = Sips.next(date, s.dayOfMonth)
        val ended = s.endDate?.let { next > LocalDate.parse(it) } == true
        if (LocalDate.parse(s.nextDate) <= date) {
            dao.upsertSip(s.copy(nextDate = next.toString(), status = if (ended) Sips.STOPPED else s.status, updatedAt = now, syncStatus = "PENDING"))
        }
        true
    }

    /** Skips the instalment due now on a reminder SIP, without recording it. */
    suspend fun skip(sipId: String, now: Long = System.currentTimeMillis()) {
        val s = dao.sip(sipId) ?: return
        dao.upsertSip(s.copy(nextDate = Sips.next(LocalDate.parse(s.nextDate), s.dayOfMonth).toString(), updatedAt = now, syncStatus = "PENDING"))
    }

    /** The 9 AM job: makes due instalments of automatic SIPs and stops SIPs past their end date. */
    suspend fun runDue(today: LocalDate, now: Long = System.currentTimeMillis()): List<Notice> {
        val notices = mutableListOf<Notice>()
        dao.sips().filter { it.status == Sips.ACTIVE }.forEach { s ->
            val end = s.endDate?.let(LocalDate::parse)
            if (s.mode == Sips.AUTO) {
                Sips.dueDates(LocalDate.parse(s.nextDate), s.dayOfMonth, end, today).forEach { d ->
                    if (recordInstalment(s.id, d, now)) {
                        val amount = Sips.versionOn(d, dao.versions(s.id).map { it.toDomain(dao.versionFunds(it.id)) })?.totalPaise ?: 0
                        notices += Notice(ReminderChannel.SIPS, s.name, Money.formatList(amount) + " added", "$ROUTE:${s.id}")
                    }
                }
            }
            val fresh = dao.sip(s.id) ?: return@forEach
            if (end != null && LocalDate.parse(fresh.nextDate) > end && fresh.status == Sips.ACTIVE) {
                dao.upsertSip(fresh.copy(status = Sips.STOPPED, updatedAt = now, syncStatus = "PENDING"))
            }
        }
        fillPendingUnits(now)
        return notices
    }

    /** A 9 AM reminder on the debit day of each reminder SIP (spec 6.5). */
    suspend fun planned(today: LocalDate, zone: ZoneId): List<PlannedReminder> =
        dao.sips().filter { it.status == Sips.ACTIVE && it.mode == Sips.REMIND }.mapNotNull { s ->
            val due = LocalDate.parse(s.nextDate)
            if (s.endDate?.let { due > LocalDate.parse(it) } == true) return@mapNotNull null
            val amount = Sips.versionOn(due, dao.versions(s.id).map { it.toDomain(dao.versionFunds(it.id)) })?.totalPaise ?: return@mapNotNull null
            PlannedReminder(
                KIND, "${s.id}:$due", Reminders.fireAt(due, zone),
                Notice(ReminderChannel.SIPS, s.name, Money.formatList(amount) + " due today. Tap to record it.", "$ROUTE:${s.id}"),
            )
        }

    /** Each instalment of an active SIP between two days (spec 6.4). */
    suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming> = dao.sips().filter { it.status == Sips.ACTIVE }.flatMap { s ->
        val versions = dao.versions(s.id).map { it.toDomain(dao.versionFunds(it.id)) }
        Sips.dueDates(LocalDate.parse(s.nextDate), s.dayOfMonth, s.endDate?.let(LocalDate::parse), to).filter { it >= from }.mapNotNull { d ->
            val amount = Sips.versionOn(d, versions)?.totalPaise ?: return@mapNotNull null
            Upcoming(UpcomingKind.SIP, s.id, s.name, d, amount, MoneyFlow.OUT, s.accountId, "Investment", "$ROUTE:${s.id}", payRoute = "$ROUTE_PAY:${s.id}:$d")
        }
    }

    private suspend fun purchase(fundId: String, transactionId: String?, sipId: String?, amountPaise: Long, date: LocalDate, now: Long) {
        val nav = dao.navOn(fundId, date.toString())
        dao.upsertFundTransaction(
            FundTransactionEntity(
                UUID.randomUUID().toString(), createdAt = now, updatedAt = now, fundId = fundId, transactionId = transactionId, sipId = sipId,
                kind = BUY, date = date.toString(), amountPaise = amountPaise,
                // Units stay 0 until that day's NAV arrives (AMFI publishes in the evening).
                unitsX10000 = nav?.let { FundMath.units(amountPaise, it) } ?: 0, navX10000 = nav ?: 0,
            ),
        )
    }

    private fun transfer(from: String, to: String?, amountPaise: Long, date: LocalDate, note: String, sipId: String?, now: Long) = TransactionEntity(
        id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, type = "TRANSFER",
        amountPaise = amountPaise, mySharePaise = amountPaise, date = date.toString(), time = null,
        accountId = from, toAccountId = to, categoryId = null, subcategoryId = null, note = note,
        direction = null, personId = null, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
        subscriptionId = null, incomeSourceId = null, sipId = sipId,
    )

    companion object {
        const val KIND = "SIP"
        const val BUY = "BUY"
        /** Notifications open the SIP: "sip:<id>". */
        const val ROUTE = "sip"
        /** Paid on Coming up (spec 14.3): "sip_pay:<id>:<date due>". */
        const val ROUTE_PAY = "sip_pay"
    }
}

private fun SipVersionEntity.toDomain(shares: List<SipVersionFundEntity>) =
    SipVersion(id, LocalDate.parse(effectiveFrom), totalAmountPaise, note, shares.map { FundShare(it.fundId, it.amountPaise) })

/** Makes due SIP instalments at the 9 AM job, and reminds about the ones you record by hand. */
class SipJobs @Inject constructor(private val repo: InvestmentRepository) : DailyTask, ReminderSource, UpcomingSource {
    override suspend fun upcoming(from: LocalDate, to: LocalDate): List<Upcoming> = repo.upcoming(from, to)
    override suspend fun run(now: Long, zone: ZoneId): List<Notice> = repo.runDue(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), now)
    override suspend fun planned(now: Long, zone: ZoneId): List<PlannedReminder> = repo.planned(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), zone)
}

@Module
@InstallIn(SingletonComponent::class)
interface SipJobsModule {
    @Binds @IntoSet fun task(jobs: SipJobs): DailyTask
    @Binds @IntoSet fun reminders(jobs: SipJobs): ReminderSource
    @Binds @IntoSet fun upcoming(jobs: SipJobs): UpcomingSource
}
