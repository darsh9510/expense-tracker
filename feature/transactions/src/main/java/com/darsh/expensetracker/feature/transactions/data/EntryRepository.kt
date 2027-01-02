package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.common.AccountMoney
import com.darsh.expensetracker.core.common.AppDay
import com.darsh.expensetracker.core.common.MonthChoice
import com.darsh.expensetracker.core.common.PayMonth
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.accounts.moveOpeningDate
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.dao.EntryListRow
import com.darsh.expensetracker.core.database.dao.HistoryDao
import com.darsh.expensetracker.core.database.dao.TransactionDao
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.entity.SyncTombstoneEntity
import com.darsh.expensetracker.core.database.entity.TransactionHistoryEntity
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.data.SplitRepository
import com.darsh.expensetracker.feature.splits.domain.SplitForm
import com.darsh.expensetracker.feature.splits.domain.SplitPlan
import com.darsh.expensetracker.feature.splits.domain.Splits
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.LinkedEntry
import com.darsh.expensetracker.feature.transactions.domain.SummaryRows
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import com.darsh.expensetracker.feature.transactions.domain.Search
import com.darsh.expensetracker.feature.transactions.domain.SearchRequest
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.HistoryAction
import com.darsh.expensetracker.feature.transactions.domain.HistoryVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import com.darsh.expensetracker.feature.transactions.domain.CleanUp
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The last add, edit or delete, kept so "Undo" can put it back (spec 2.10).
 * [before], [tagIdsBefore] and [splitBefore] are the entry as it was before an edit.
 */
data class SavedEntry(
    val id: String,
    val action: HistoryAction,
    val before: TransactionEntity? = null,
    val tagIdsBefore: List<String> = emptyList(),
    val splitBefore: SplitPlan? = null,
) {
    /** The bar's text: "Saved", "Updated" or "Moved to Trash". */
    val message: String get() = when (action) {
        HistoryAction.CREATE -> "Saved"
        HistoryAction.EDIT -> "Updated"
        HistoryAction.DELETE -> "Moved to Trash"
        HistoryAction.RESTORE -> "Restored"
    }
}

/** An entry in Trash with when it was deleted (spec 2.11). */
/** An entry on an account's page with what it did to that account's balance: + in, - out (spec 13.1). */
/** The entry type of a balance fix (spec 13.2). */
const val FIX_TYPE = "ADJUSTMENT"

data class AccountEntry(val row: EntryRow, val changePaise: Long)

/** A transfer still to send back (spec 21.2): [fromName] to [toName] is the way it went. */
data class ToSendBack(
    val id: String, val date: String, val amountPaise: Long, val leftPaise: Long,
    val fromName: String, val toName: String, val note: String?,
    /** Dated ahead: it's listed so it can be found, but its money hasn't moved, so there is nothing to send back yet. */
    val planned: Boolean = false,
)

/** Any transfer on the page where earlier ones are marked (spec 21.2). [leftPaise] is null while it isn't marked. */
data class TransferToMark(
    val id: String, val date: String, val amountPaise: Long, val leftPaise: Long?,
    val fromName: String, val toName: String, val note: String?, val planned: Boolean = false,
) {
    val marked: Boolean get() = leftPaise != null
}

data class TrashItem(
    val row: EntryRow,
    val deletedAt: Long?,
    /** When the clean up deletes it for good (spec 9.4), or null for "Never". */
    val goesAt: Long? = null,
)

/** Saves and loads entries, with their edit history, Undo and Trash (specs 2.4 to 2.11). */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Singleton
class EntryRepository @Inject constructor(
    private val dao: TransactionDao,
    private val tags: TagRepository,
    private val settings: SettingsStore,
    private val accounts: AccountDao,
    private val history: HistoryDao,
    private val splits: SplitRepository,
) {
    /** Entries already there that a new one would repeat (spec 15.5). Times as "13:10", or null. */
    suspend fun sameAs(key: com.darsh.expensetracker.feature.transactions.domain.SavedTwice.Key): List<com.darsh.expensetracker.core.database.dao.EntryListRow> =
        dao.sameAs(key.type, key.amountPaise, key.accountId, key.date)

    /** How often each category was used by [type] entries in the last 90 days (spec 9.8: most used first). */
    suspend fun categoryUse(type: EntryType, today: LocalDate = LocalDate.now()): Map<String, Int> =
        dao.categoryUse(today.minusDays(90).toString(), type.name).associate { it.categoryId to it.uses }

    /**
     * "Count it from" (spec 10.1): moves the opening date of each of [accountIds] back to [date].
     * Only the date changes; the opening balance stays the same number.
     */
    suspend fun moveOpeningDate(accountIds: List<String>, date: String, now: Long = System.currentTimeMillis()) =
        accounts.moveOpeningDate(accountIds, date, now)

    /** Every account's id and name for the search filters (spec 21.4), archived ones last because their entries are still found. */
    fun observeAccountsToFilter(): Flow<List<Pair<String, String>>> =
        accounts.observeWithBalances().map { list -> list.sortedBy { it.isArchived }.map { it.id to it.name } }.distinctUntilChanged()

    /** Accounts that can take a new entry: not archived. */
    fun observeAccounts(): Flow<List<AccountWithBalance>> = accounts.observeWithBalances().map { list -> list.filter { !it.isArchived } }

    /** A month's entries, newest first (spec 2.13). One month at a time keeps the list quick. */
    /** The entries of [month], which follows the month start day (spec 18.1) even when it changes. */
    fun observeMonth(month: YearMonth): Flow<List<EntryRow>> = PayMonth.day.flatMapLatest {
        val (from, to) = EntryList.monthRange(month)
        dao.observeBetween(from, to).map { rows -> rows.map { it.toRow() } }
    }

    /**
     * One account's entries for a month, newest first, each with what it did to the account's balance (spec 13.1).
     * Entries dated before the account's opening date [openingDate] are listed but change nothing (spec 10.1).
     */
    fun observeAccountMonth(accountId: String, openingDate: String, month: YearMonth): Flow<List<AccountEntry>> = PayMonth.day.flatMapLatest {
        val (from, to) = EntryList.monthRange(month)
        kotlinx.coroutines.flow.combine(
            dao.observeFromAccountBetween(accountId, from, to),
            dao.observeIntoAccountBetween(accountId, from, to),
        ) { outs, ins ->
            fun counted(r: EntryListRow) = r.date >= openingDate
            val all = outs.map { AccountEntry(it.toRow(), if (counted(it)) AccountMoney.change(it.type, it.direction, it.amountPaise, false) else 0) } +
                ins.map { AccountEntry(it.toRow(), if (counted(it)) AccountMoney.change(it.type, it.direction, it.amountPaise, true) else 0) }
            all.sortedWith(compareByDescending<AccountEntry> { it.row.date }.thenBy { it.row.time == null }.thenByDescending { it.row.time ?: "" })
        }
    }

    /**
     * Adds or changes a balance fix (spec 13.2): one ADJUSTMENT entry on [accountId], [direction] IN or OUT, for
     * [amountPaise]. It moves the balance and net worth only. Saved in the entry's edit history. Returns its id.
     */
    suspend fun saveBalanceFix(
        id: String?, accountId: String, direction: String, amountPaise: Long, date: String, note: String?,
        now: Long = System.currentTimeMillis(),
    ): String {
        require(amountPaise > 0 && (direction == "IN" || direction == "OUT"))
        val before = id?.let { dao.get(it) }
        val row = TransactionEntity(
            id = before?.id ?: UUID.randomUUID().toString(), createdAt = before?.createdAt ?: now, updatedAt = now,
            type = FIX_TYPE, amountPaise = amountPaise, mySharePaise = amountPaise, date = date, time = before?.time,
            accountId = accountId, toAccountId = null, categoryId = null, subcategoryId = null,
            note = note?.trim()?.takeIf { it.isNotEmpty() }, direction = direction, personId = null, paidByPersonId = null,
            refundOfId = null, recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        )
        dao.upsert(row)
        record(row, if (before == null) HistoryAction.CREATE else HistoryAction.EDIT, now)
        return row.id
    }

    /** A balance fix that isn't in Trash, or null when [id] is anything else (spec 13.2). */
    suspend fun loadBalanceFix(id: String): TransactionEntity? = dao.get(id)?.takeIf { it.type == FIX_TYPE && !it.isDeleted }

    /** The month of your first entry, or null with none (specs 13.5 and 13.7). */
    /** The day of your first ever entry (spec 13.7). */
    fun observeFirstDate(): Flow<LocalDate?> = dao.observeFirstDate().map { d -> d?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() } }

    /** Days with an entry you added yourself, between two days (spec 13.7). */
    fun observeHandDays(from: LocalDate, to: LocalDate): Flow<Set<LocalDate>> =
        dao.observeHandDays(from.toString(), to.toString()).map { days -> days.mapNotNull { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }.toSet() }

    /** The days (in the phone's time zone) you saved an entry yourself, from [from] on (spec 17.9). */
    fun observeSavedDays(from: LocalDate, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Flow<Set<LocalDate>> =
        dao.observeSavedTimes(from.atStartOfDay(zone).toInstant().toEpochMilli())
            .map { times -> times.map { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.toSet() }

    fun observeFirstMonth(): Flow<YearMonth?> =
        kotlinx.coroutines.flow.combine(dao.observeFirstDate(), PayMonth.day) { d, start -> d?.let { PayMonth.of(java.time.LocalDate.parse(it), start) } }

    /**
     * The last month Entries, the account page and the category page can open (spec 21.1): this month, or the month
     * of the furthest planned entry. Follows the month start day and the date.
     */
    fun observeLastMonth(today: () -> LocalDate = { LocalDate.now() }): Flow<YearMonth> =
        kotlinx.coroutines.flow.combine(dao.observeLastDate(), PayMonth.day, AppDay.days(today)) { d, start, day ->
            val furthest = d?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
            MonthChoice.last(furthest, PayMonth.of(day, start))
        }.distinctUntilChanged()

    /** Planned entries after [today] up to [to], soonest first, for Coming up (spec 21.1). */
    suspend fun planned(today: LocalDate, to: LocalDate): List<TransactionEntity> = dao.planned(today.toString(), to.toString())

    /** Each month's net change on an account up to today, for its balance line (spec 13.1). */
    fun observeAccountMonthChanges(accountId: String): Flow<Map<YearMonth, Long>> =
        kotlinx.coroutines.flow.combine(AppDay.days().flatMapLatest { dao.observeMonthChanges(accountId, it.toString()) }, PayMonth.day) { rows, start ->
            rows.groupBy { PayMonth.of(java.time.LocalDate.parse(it.month), start) }.mapValues { (_, v) -> v.sumOf { it.changePaise } }
        }

    /** Entries between two days (inclusive), for Home's week and today totals (spec 11.2). */
    fun observeBetween(from: String, to: String): Flow<List<EntryRow>> = dao.observeBetween(from, to).map { rows -> rows.map { it.toRow() } }

    /** Refunds of expenses dated between two days, whenever they arrived (spec 2.6), for Home (spec 11.2). */
    fun observeRefundsBetween(from: String, to: String): Flow<List<EntryRow>> =
        dao.observeRefundsOfExpensesBetween(from, to).map { rows -> rows.map { it.toRow() } }

    /** The latest entries up to today, for Home. */
    fun observeRecent(limit: Int, today: String = LocalDate.now().toString()): Flow<List<EntryRow>> =
        dao.observeRecent(today, limit).map { rows -> rows.map { it.toRow() } }

    /** Refunds of expenses dated between two days, whenever they arrived, with the expense's category (spec 13.3). */
    fun observeRefundsOfExpensesBetween(from: String, to: String): Flow<List<EntryRow>> =
        dao.observeRefundsOfExpensesBetween(from, to).map { rows -> rows.map { it.toRow() } }

    /** Refunds of the month's expenses, whenever they arrived (spec 2.6). */
    fun observeRefundsOfMonth(month: YearMonth): Flow<List<EntryRow>> = PayMonth.day.flatMapLatest {
        val (from, to) = EntryList.monthRange(month)
        dao.observeRefundsOfExpensesBetween(from, to).map { rows -> rows.map { it.toRow() } }
    }

    /** Recent expenses a refund can be linked to. */
    suspend fun recentExpenses(limit: Int = 30, today: String = LocalDate.now().toString()): List<TransactionEntity> =
        dao.recentExpenses(today, limit)

    suspend fun get(id: String): TransactionEntity? = dao.get(id)

    /** How much of an expense has been refunded, leaving out [exceptRefundId]. */
    suspend fun refundedSoFar(expenseId: String, exceptRefundId: String? = null): Long =
        dao.refundedSoFar(expenseId, exceptRefundId ?: "")

    /** Search (spec 2.12): entries not in Trash matching [request], newest first, at most [Search.LIMIT]. */
    fun search(request: SearchRequest): Flow<List<EntryRow>> = dao.search(
        hasText = if (request.hasText) 1 else 0, ftsQuery = request.ftsQuery, like = request.like,
        textAmount = request.textAmount, minPaise = request.minPaise, maxPaise = request.maxPaise,
        fromDate = request.fromDate, toDate = request.toDate, type = request.type,
        anyAccount = if (request.accountIds.isEmpty()) 1 else 0, accountIds = request.accountIds, limit = Search.LIMIT,
    ).map { rows -> rows.map { it.toRow() } }

    /**
     * Every marked transfer with money still to go back, of any month, oldest first (spec 21.2).
     * One that has fully gone back is left out, and returns if its return is moved to Trash.
     */
    fun observeToSendBack(today: () -> LocalDate = { LocalDate.now() }): Flow<List<ToSendBack>> = flow {
        val day = today().toString()
        emitAll(
            dao.observeMarkedTransfers(SendBack.TAG, day).map { rows ->
                rows.map {
                    ToSendBack(
                        it.id, it.date, it.amountPaise, SendBack.left(it.amountPaise, it.returnedPaise),
                        it.accountName ?: "-", it.toAccountName ?: "-", it.note, EntryForm.isUpcoming(it.date, day),
                    )
                }.filter { it.leftPaise > 0 }
            },
        )
    }

    /** Every transfer of any month, newest first, marked or not, so earlier ones can be marked (spec 21.2). Returns are left out. */
    fun observeTransfersToMark(today: () -> LocalDate = { LocalDate.now() }): Flow<List<TransferToMark>> = flow {
        val day = today().toString()
        emitAll(
            dao.observeTransfersToMark(SendBack.TAG, day).map { rows ->
                rows.map {
                    TransferToMark(
                        it.id, it.date, it.amountPaise, if (it.marked) SendBack.left(it.amountPaise, it.returnedPaise) else null,
                        it.accountName ?: "-", it.toAccountName ?: "-", it.note, EntryForm.isUpcoming(it.date, day),
                    )
                }
            },
        )
    }

    /** Marks a saved transfer to send back, or takes the mark off (spec 21.2). Like the form's switch, it's an edit in its history. */
    suspend fun markToSendBack(id: String, on: Boolean) {
        if (dao.get(id)?.type != EntryType.TRANSFER.name) return
        bulkTag(listOf(id), tags.findOrCreate(SendBack.TAG) ?: return, on)
    }

    /** What is left to send back of transfer [id], leaving out [exceptReturnId] (the return being edited). Null if it's gone. */
    suspend fun leftToSendBack(id: String, exceptReturnId: String? = null, today: LocalDate = LocalDate.now()): Long? {
        val t = dao.get(id)?.takeIf { !it.isDeleted && it.type == EntryType.TRANSFER.name } ?: return null
        val returned = dao.returnsOf(id).filter { it.id != exceptReturnId && it.date <= today.toString() }.sumOf { it.amountPaise }
        return SendBack.left(t.amountPaise, returned)
    }

    private fun EntryListRow.toRow() = EntryRow(
        id, type, amountPaise, mySharePaise, date, time, note, refundOfId, categoryId, categoryName, subcategoryName,
        categoryIcon, categoryColor, accountName, toAccountName, recurringRuleId, direction, personName, paidByName, debtKind,
    )

    /** The account used on the last saved entry, preselected next time. */
    suspend fun lastAccountId(): String? = settings.getString(SettingsStore.Key.LastEntryAccountId).ifEmpty { null }

    /** The saved rows for an entry's summary page (spec 10.4 item 2), or null if it's gone or in Trash. */
    suspend fun summaryRows(id: String): SummaryRows? {
        val t = dao.get(id) ?: return null
        if (t.isDeleted) return null
        val tagNames = tags.observe().first().associate { it.id to it.name }
        val link = { e: TransactionEntity -> LinkedEntry(e.id, e.date, e.amountPaise) }
        val names = tags.tagIdsOf(id).mapNotNull(tagNames::get)
        val isTransfer = t.type == EntryType.TRANSFER.name
        return SummaryRows(
            id = t.id, type = t.type, amountPaise = t.amountPaise, mySharePaise = t.mySharePaise, date = t.date, time = t.time,
            categoryId = t.categoryId, subcategoryId = t.subcategoryId, accountId = t.accountId, toAccountId = t.toAccountId,
            note = t.note, tags = names,
            shares = splits.shares(id), paidByPersonId = t.paidByPersonId,
            refunds = when {
                t.type == "EXPENSE" -> dao.refundsOf(id).sortedBy { it.date }.map(link)
                isTransfer -> dao.returnsOf(id).map(link)
                else -> emptyList()
            },
            refundOf = t.refundOfId?.let { dao.get(it) }?.takeIf { !it.isDeleted && (!isTransfer || it.type == t.type) }?.let(link),
            recurringRuleId = t.recurringRuleId, sipId = t.sipId, subscriptionId = t.subscriptionId, incomeSourceId = t.incomeSourceId,
            historyRows = history.observe(id).first().size,
            sendBackLeftPaise = if (isTransfer && names.any(SendBack::isTag)) leftToSendBack(id) else null,
        )
    }

    /** A saved entry as a form, for editing. Null if it's gone or isn't an expense or income. */
    suspend fun load(id: String): EntryForm? {
        val t = dao.get(id) ?: return null
        if (t.isDeleted || EntryType.entries.none { it.name == t.type }) return null
        val tagNames = tags.observe().first().associate { it.id to it.name }
        return EntryForm(
            type = EntryType.from(t.type),
            amountText = EntryForm.amountText(t.amountPaise),
            categoryId = t.categoryId,
            subcategoryId = t.subcategoryId,
            accountId = t.accountId,
            toAccountId = t.toAccountId,
            refundOfId = t.refundOfId,
            date = t.date,
            time = t.time,
            note = t.note.orEmpty(),
            tags = tags.tagIdsOf(id).mapNotNull(tagNames::get),
            split = splits.load(id, t.paidByPersonId)?.let(SplitForm::from),
        )
    }

    /**
     * Saves a new entry ([id] null) or changes one. Returns what changed, or the message to show.
     * My share is the whole amount, except on a split bill (spec 3.3) or a refund of one, where it is
     * your part. A transfer has no category, so it never counts as spending or income.
     */
    suspend fun save(
        id: String?,
        typed: EntryForm,
        now: Long = System.currentTimeMillis(),
        /** Set when a recurring rule makes the entry (spec 2.7). Its history marks it as made by the app. */
        recurringRuleId: String? = null,
    ): Result<SavedEntry> {
        val valid = when (val r = typed.validate()) {
            is EntryForm.Result.Invalid -> return Result.failure(IllegalArgumentException(r.message))
            is EntryForm.Result.Valid -> r
        }
        var form = typed
        val plan = form.split?.takeIf { form.type == EntryType.EXPENSE }?.toPlan(valid.amountPaise)
        plan?.let { Splits.error(valid.amountPaise, it) }?.let { return Result.failure(IllegalArgumentException(it)) }
        if (form.type == EntryType.REFUND) {
            val original = form.refundOfId?.let { dao.get(it) }
            if (form.refundOfId != null && (original == null || original.isDeleted)) {
                return Result.failure(IllegalArgumentException("The expense this refund belongs to is gone."))
            }
            if (original != null) {
                EntryForm.refundError(valid.amountPaise, original.amountPaise, dao.refundedSoFar(original.id, id ?: ""))
                    ?.let { return Result.failure(IllegalArgumentException(it)) }
                // A refund takes the expense's category, so the right category goes down (spec 2.6).
                form = form.copy(categoryId = original.categoryId, subcategoryId = original.subcategoryId)
            } else {
                // Cashback on its own counts as income under "Cashback and rewards".
                form = form.copy(categoryId = EntryForm.CASHBACK_CATEGORY_ID, subcategoryId = null)
            }
        }
        val before = id?.let { dao.get(it) }
        val tagIdsBefore = id?.let { tags.tagIdsOf(it) }.orEmpty()
        val splitBefore = before?.let { splits.load(it.id, it.paidByPersonId) }
        // Someone else paid: no money left your accounts (spec 3.4).
        val accountId = if (plan?.paidBy != null) null else form.accountId
        val myShare = myShareOf(form.type.name, valid.amountPaise, plan, form.refundOfId)
        val entry = before?.copy(
            type = form.type.name, amountPaise = valid.amountPaise, mySharePaise = myShare,
            date = form.date, time = form.time, accountId = accountId, toAccountId = form.toAccountId,
            paidByPersonId = plan?.paidBy,
            refundOfId = form.refundOfId, categoryId = form.categoryId, subcategoryId = form.subcategoryId, note = valid.note, updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: TransactionEntity(
            id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now,
            type = form.type.name, amountPaise = valid.amountPaise, mySharePaise = myShare,
            date = form.date, time = form.time, accountId = accountId, toAccountId = form.toAccountId,
            categoryId = form.categoryId, subcategoryId = form.subcategoryId, note = valid.note,
            direction = null, personId = null, paidByPersonId = plan?.paidBy, refundOfId = form.refundOfId,
            recurringRuleId = recurringRuleId, subscriptionId = null, incomeSourceId = null, sipId = null,
        )
        dao.upsert(entry)
        writeSplit(entry, plan, hadSplit = splitBefore != null, now)
        setTags(entry.id, valid.tags.mapNotNull { tags.findOrCreate(it, now) }, now)
        if (recurringRuleId == null) accountId?.let { settings.set(SettingsStore.Key.LastEntryAccountId, it, now) }
        val action = if (before == null) HistoryAction.CREATE else HistoryAction.EDIT
        record(entry, action, now, automatic = recurringRuleId != null && before == null)
        return Result.success(SavedEntry(entry.id, action, before, tagIdsBefore, splitBefore))
    }

    /**
     * Your part of an entry: the whole amount, your share of a split bill, or your part of a refund
     * of a split bill (split the same way as the bill, spec 3.3).
     */
    private suspend fun myShareOf(type: String, amountPaise: Long, plan: SplitPlan?, refundOfId: String?): Long {
        if (plan != null) return Splits.myShare(amountPaise, plan)
        if (type == EntryType.REFUND.name && refundOfId != null) {
            val bill = dao.get(refundOfId) ?: return amountPaise
            val billSplit = splits.load(bill.id, bill.paidByPersonId) ?: return amountPaise
            return Splits.refund(amountPaise, bill.amountPaise, billSplit, "", null).first
        }
        return amountPaise
    }

    /**
     * Writes an entry's split and ledger lines (specs 3.2 and 3.3): a split bill's, or a refund's
     * share of its bill's split. An entry that is no longer split loses its split and lines.
     */
    private suspend fun writeSplit(entry: TransactionEntity, plan: SplitPlan?, hadSplit: Boolean, now: Long) {
        if (plan != null) {
            splits.save(entry.id, entry.amountPaise, plan, entry.date, entry.note, now)
            return
        }
        if (hadSplit) splits.remove(entry.id, now)
        val bill = entry.refundOfId?.takeIf { entry.type == EntryType.REFUND.name }?.let { dao.get(it) }
        val billSplit = bill?.let { splits.load(it.id, it.paidByPersonId) }
        if (bill != null && billSplit != null) {
            splits.saveRefund(entry.id, entry.amountPaise, bill.id, bill.amountPaise, billSplit, entry.date, entry.note, now)
        } else if (!hadSplit) {
            // A refund no longer linked to a split bill keeps no lines.
            splits.remove(entry.id, now)
        }
    }

    /**
     * Undoes the last action exactly (spec 2.10): an add goes to Trash (still recoverable),
     * an edit gets its old values and tags back, and a delete comes back out of Trash.
     */
    suspend fun undo(saved: SavedEntry, now: Long = System.currentTimeMillis()) {
        when (saved.action) {
            HistoryAction.CREATE -> moveToTrash(saved.id, now)
            HistoryAction.EDIT -> {
                val old = saved.before ?: return
                val restored = old.copy(updatedAt = now, syncStatus = SyncStatus.PENDING)
                dao.upsert(restored)
                writeSplit(restored, saved.splitBefore, hadSplit = splits.load(saved.id, null) != null, now)
                setTags(saved.id, saved.tagIdsBefore, now)
                record(restored, HistoryAction.EDIT, now)
            }
            HistoryAction.DELETE -> restore(saved.id, now)
            HistoryAction.RESTORE -> moveToTrash(saved.id, now)
        }
    }

    /**
     * Delete moves the entry to Trash, where it can be restored (spec 2.11).
     * An expense takes its refunds with it, with the same time, so restoring brings both back (spec 2.6).
     */
    suspend fun moveToTrash(id: String, now: Long = System.currentTimeMillis()): SavedEntry? {
        val t = dao.get(id) ?: return null
        if (t.isDeleted) return null
        val refunds = if (t.type == "EXPENSE") dao.refundsOf(id) else emptyList()
        (listOf(t) + refunds).forEach {
            val trashed = it.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING)
            dao.upsert(trashed)
            record(trashed, HistoryAction.DELETE, now)
        }
        return SavedEntry(id, HistoryAction.DELETE)
    }

    /**
     * Brings an entry back from Trash with its tags (spec 2.11). An expense brings back the refunds
     * that went with it; a refund whose expense is in Trash brings the expense back too.
     */
    suspend fun restore(id: String, now: Long = System.currentTimeMillis()) {
        val t = dao.get(id) ?: return
        if (!t.isDeleted) return
        val group = mutableListOf(t)
        // A return belongs to its transfer but stands on its own: only a refund brings its expense back (spec 21.2).
        val original = t.refundOfId?.takeIf { t.type == EntryType.REFUND.name }?.let { dao.get(it) }?.takeIf { it.isDeleted }
        if (original != null) group += original
        val expense = original ?: t.takeIf { it.type == "EXPENSE" }
        if (expense?.deletedAt != null) group += dao.refundsTrashedWith(expense.id, expense.deletedAt!!)
        group.distinctBy { it.id }.forEach {
            val back = it.copy(isDeleted = false, deletedAt = null, updatedAt = now, syncStatus = SyncStatus.PENDING)
            dao.upsert(back)
            record(back, HistoryAction.RESTORE, now)
        }
    }

    /** Entries in Trash, most recently deleted first. */
    fun observeTrash(): Flow<List<TrashItem>> = combine(dao.observeTrash(), settings.observeString(SettingsStore.Key.TrashKeepDays)) { rows, keep ->
        val goes = CleanUp.goesAt(rows.map { CleanUp.Trashed(it.id, it.deletedAt, it.refundOfId.takeIf { _ -> it.type == EntryType.REFUND.name }) }, CleanUp.parse(keep))
        rows.map {
            TrashItem(
                EntryRow(
                    it.id, it.type, it.amountPaise, it.mySharePaise, it.date, it.time, it.note, it.refundOfId,
                    it.categoryId, it.categoryName, it.subcategoryName, it.categoryIcon, it.categoryColor,
                    it.accountName, it.toAccountName, it.recurringRuleId, it.direction, it.personName, it.paidByName, it.debtKind,
                ),
                it.deletedAt,
                goes[it.id],
            )
        }
    }

    /**
     * Removes an entry in Trash for good (spec 2.11), with its tag links. An expense takes its refunds
     * with it. Each removed row is written to `sync_tombstones` so a later sync can't bring it back.
     * Its edit history is marked deleted and stays for 90 days (specs 2.9, 9.4).
     */
    suspend fun deleteForever(id: String, now: Long = System.currentTimeMillis()) {
        val t = dao.get(id) ?: return
        if (!t.isDeleted) return
        val rows = listOf(t) + if (t.type == "EXPENSE") dao.allRefundsOf(id) else emptyList()
        // Money sent back did move, so the returns stay, no longer linked to a transfer that's gone (spec 21.2).
        if (t.type == EntryType.TRANSFER.name) dao.allReturnsOf(id).forEach {
            dao.upsert(it.copy(refundOfId = null, updatedAt = now, syncStatus = SyncStatus.PENDING))
        }
        rows.forEach { row ->
            splits.remove(row.id, now)
            dao.tagLinkIds(row.id).forEach { history.insertTombstone(SyncTombstoneEntity("transaction_tags", it, now)) }
            dao.deleteTagLinksForGood(row.id)
            dao.deleteForGood(row.id)
            history.insertTombstone(SyncTombstoneEntity("transactions", row.id, now))
            history.markGone(row.id, now)
        }
    }

    /** Deletes everything in Trash for good. */
    suspend fun emptyTrash(now: Long = System.currentTimeMillis()) {
        dao.trashIds().forEach { deleteForever(it, now) }
    }

    /** An entry's versions, oldest first (spec 2.9). */
    fun observeHistory(id: String): Flow<List<HistoryVersion>> = history.observe(id).map { rows ->
        rows.map { HistoryVersion(it.version, HistoryAction.from(it.action), it.createdAt, SnapshotCodec.decode(it.snapshot)) }
    }

    /** Makes the entry look like [version] again. This is saved as a new edit (spec 2.9). */
    suspend fun restoreVersion(id: String, version: Int, now: Long = System.currentTimeMillis()): Result<SavedEntry> {
        val row = history.get(id, version) ?: return Result.failure(IllegalArgumentException("That version is gone."))
        return save(id, SnapshotCodec.decode(row.snapshot).toForm(), now)
    }

    /** Every account name, archived ones included, for describing history. */
    fun observeAllAccountNames(): Flow<Map<String, String>> =
        accounts.observeWithBalances().map { list -> list.associate { it.id to it.name } }

    /** What a change to many entries did (spec 13.8): the entries changed, and the kinds left as they were. */
    data class BulkResult(val changed: List<String>, val skipped: List<com.darsh.expensetracker.feature.transactions.domain.BulkEdit.Kind>)

    /**
     * Sets the category of many entries (spec 13.8): only entries of the category's kind change. An expense's
     * refunds follow its new category, as they do when saved. A split bill keeps its split. Run inside one
     * database transaction (BulkEditor), so either all of it goes through or none of it.
     */
    suspend fun bulkCategory(ids: List<String>, categoryId: String, subcategoryId: String?, categoryKind: String, now: Long = System.currentTimeMillis()): BulkResult {
        val changed = mutableListOf<String>()
        val skipped = mutableListOf<com.darsh.expensetracker.feature.transactions.domain.BulkEdit.Kind>()
        for (id in ids) {
            val t = dao.get(id)?.takeIf { !it.isDeleted } ?: continue
            if (!com.darsh.expensetracker.feature.transactions.domain.BulkEdit.canSetCategory(t.type, categoryKind)) {
                skipped += com.darsh.expensetracker.feature.transactions.domain.BulkEdit.kindOf(t.type, t.paidByPersonId != null)
                continue
            }
            val moved = t.copy(categoryId = categoryId, subcategoryId = subcategoryId, updatedAt = now, syncStatus = SyncStatus.PENDING)
            dao.upsert(moved)
            record(moved, HistoryAction.EDIT, now)
            changed += id
            if (t.type == "EXPENSE") dao.refundsOf(id).forEach { r ->
                val follows = r.copy(categoryId = categoryId, subcategoryId = subcategoryId, updatedAt = now, syncStatus = SyncStatus.PENDING)
                dao.upsert(follows)
                record(follows, HistoryAction.EDIT, now)
            }
        }
        return BulkResult(changed, skipped)
    }

    /** Sets the account of many entries (spec 13.8): expenses, income and refunds; never transfers, loans or bills someone else paid. */
    suspend fun bulkAccount(ids: List<String>, accountId: String, now: Long = System.currentTimeMillis()): BulkResult {
        val changed = mutableListOf<String>()
        val skipped = mutableListOf<com.darsh.expensetracker.feature.transactions.domain.BulkEdit.Kind>()
        for (id in ids) {
            val t = dao.get(id)?.takeIf { !it.isDeleted } ?: continue
            val paidByOther = t.paidByPersonId != null
            if (!com.darsh.expensetracker.feature.transactions.domain.BulkEdit.canSetAccount(t.type, paidByOther)) {
                skipped += com.darsh.expensetracker.feature.transactions.domain.BulkEdit.kindOf(t.type, paidByOther)
                continue
            }
            val moved = t.copy(accountId = accountId, updatedAt = now, syncStatus = SyncStatus.PENDING)
            dao.upsert(moved)
            record(moved, HistoryAction.EDIT, now)
            changed += id
        }
        return BulkResult(changed, skipped)
    }

    /** Adds a tag to, or takes it off, many entries (spec 13.8). An entry that already has it keeps one link. */
    suspend fun bulkTag(ids: List<String>, tagId: String, add: Boolean, now: Long = System.currentTimeMillis()): BulkResult {
        val changed = mutableListOf<String>()
        for (id in ids) {
            val t = dao.get(id)?.takeIf { !it.isDeleted } ?: continue
            val has = tagId in tags.tagIdsOf(id)
            if (add && !has) tags.tagEntry(id, tagId, now)
            if (!add && has) tags.untagEntry(id, tagId, now)
            if (add != has) {
                val touched = t.copy(updatedAt = now, syncStatus = SyncStatus.PENDING)
                dao.upsert(touched)
                record(touched, HistoryAction.EDIT, now)
            }
            changed += id
        }
        return BulkResult(changed, emptyList())
    }

    /** Moves many entries to Trash (spec 13.8). Each comes back from Trash like any entry. */
    suspend fun bulkTrash(ids: List<String>, now: Long = System.currentTimeMillis()): BulkResult =
        BulkResult(ids.filter { moveToTrash(it, now) != null }, emptyList())

    /** Writes the next version of an entry's history: a full copy with its tag names. */
    private suspend fun record(t: TransactionEntity, action: HistoryAction, now: Long, automatic: Boolean = false) {
        val tagNames = tags.observe().first().associate { it.id to it.name }
        val snapshot = SnapshotCodec.of(t, tags.tagIdsOf(t.id).mapNotNull(tagNames::get), automatic, splits.load(t.id, t.paidByPersonId))
        history.insert(
            TransactionHistoryEntity(
                id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, transactionId = t.id,
                version = history.lastVersion(t.id) + 1, action = action.name, snapshot = SnapshotCodec.encode(snapshot),
            ),
        )
    }

    private suspend fun setTags(transactionId: String, wanted: List<String>, now: Long) {
        val current = tags.tagIdsOf(transactionId)
        current.filter { it !in wanted }.forEach { tags.untagEntry(transactionId, it, now) }
        wanted.filter { it !in current }.forEach { tags.tagEntry(transactionId, it, now) }
    }
}
