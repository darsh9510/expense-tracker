package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.dao.EntryListRow
import com.darsh.expensetracker.core.database.dao.TransactionDao
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import com.darsh.expensetracker.feature.transactions.domain.EntryRow
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What a save changed, kept so "Undo" can put it back. */
data class SavedEntry(val id: String, val before: TransactionEntity?, val tagIdsBefore: List<String>)

/** Saves and loads expenses and income (spec 2.4). */
@Singleton
class EntryRepository @Inject constructor(
    private val dao: TransactionDao,
    private val tags: TagRepository,
    private val settings: SettingsStore,
    private val accounts: AccountDao,
) {
    /** Accounts that can take a new entry: not archived. */
    fun observeAccounts(): Flow<List<AccountWithBalance>> = accounts.observeWithBalances().map { list -> list.filter { !it.isArchived } }

    /** A month's entries, newest first (spec 2.13). One month at a time keeps the list quick. */
    fun observeMonth(month: YearMonth): Flow<List<EntryRow>> {
        val (from, to) = EntryList.monthRange(month)
        return dao.observeBetween(from, to).map { rows -> rows.map { it.toRow() } }
    }

    /** The latest entries up to today, for Home. */
    fun observeRecent(limit: Int, today: String = LocalDate.now().toString()): Flow<List<EntryRow>> =
        dao.observeRecent(today, limit).map { rows -> rows.map { it.toRow() } }

    /** Refunds of the month's expenses, whenever they arrived (spec 2.6). */
    fun observeRefundsOfMonth(month: YearMonth): Flow<List<EntryRow>> {
        val (from, to) = EntryList.monthRange(month)
        return dao.observeRefundsOfExpensesBetween(from, to).map { rows -> rows.map { it.toRow() } }
    }

    /** Recent expenses a refund can be linked to. */
    suspend fun recentExpenses(limit: Int = 30, today: String = LocalDate.now().toString()): List<TransactionEntity> =
        dao.recentExpenses(today, limit)

    suspend fun get(id: String): TransactionEntity? = dao.get(id)

    /** How much of an expense has been refunded, leaving out [exceptRefundId]. */
    suspend fun refundedSoFar(expenseId: String, exceptRefundId: String? = null): Long =
        dao.refundedSoFar(expenseId, exceptRefundId ?: "")

    private fun EntryListRow.toRow() = EntryRow(
        id, type, amountPaise, mySharePaise, date, time, note, refundOfId, categoryId, categoryName, subcategoryName,
        categoryIcon, categoryColor, accountName, toAccountName,
    )

    /** The account used on the last saved entry, preselected next time. */
    suspend fun lastAccountId(): String? = settings.getString(SettingsStore.Key.LastEntryAccountId).ifEmpty { null }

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
        )
    }

    /**
     * Saves a new entry ([id] null) or changes one. Returns what changed, or the message to show.
     * My share is the whole amount (splits come in v0.3). A transfer has no category,
     * so it never counts as spending or income.
     */
    suspend fun save(id: String?, typed: EntryForm, now: Long = System.currentTimeMillis()): Result<SavedEntry> {
        val valid = when (val r = typed.validate()) {
            is EntryForm.Result.Invalid -> return Result.failure(IllegalArgumentException(r.message))
            is EntryForm.Result.Valid -> r
        }
        var form = typed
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
        val entry = before?.copy(
            type = form.type.name, amountPaise = valid.amountPaise, mySharePaise = valid.amountPaise,
            date = form.date, time = form.time, accountId = form.accountId, toAccountId = form.toAccountId,
            refundOfId = form.refundOfId, categoryId = form.categoryId, subcategoryId = form.subcategoryId, note = valid.note, updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: TransactionEntity(
            id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now,
            type = form.type.name, amountPaise = valid.amountPaise, mySharePaise = valid.amountPaise,
            date = form.date, time = form.time, accountId = form.accountId, toAccountId = form.toAccountId,
            categoryId = form.categoryId, subcategoryId = form.subcategoryId, note = valid.note,
            direction = null, personId = null, paidByPersonId = null, refundOfId = form.refundOfId,
            recurringRuleId = null, subscriptionId = null, incomeSourceId = null, sipId = null,
        )
        dao.upsert(entry)
        setTags(entry.id, valid.tags.mapNotNull { tags.findOrCreate(it, now) }, now)
        form.accountId?.let { settings.set(SettingsStore.Key.LastEntryAccountId, it, now) }
        return Result.success(SavedEntry(entry.id, before, tagIdsBefore))
    }

    /** Puts things back as they were before [saved]. A brand-new entry disappears completely. */
    suspend fun undo(saved: SavedEntry, now: Long = System.currentTimeMillis()) {
        if (saved.before == null) {
            dao.deleteTagLinksForGood(saved.id)
            dao.deleteForGood(saved.id)
        } else {
            dao.upsert(saved.before.copy(updatedAt = now, syncStatus = SyncStatus.PENDING))
            setTags(saved.id, saved.tagIdsBefore, now)
        }
    }

    /**
     * Delete moves the entry to Trash, where it can be restored (spec 2.11).
     * An expense takes its refunds with it, with the same time, so restoring can bring both back (spec 2.6).
     */
    suspend fun moveToTrash(id: String, now: Long = System.currentTimeMillis()) {
        val t = dao.get(id) ?: return
        val refunds = if (t.type == "EXPENSE") dao.refundsOf(id) else emptyList()
        (listOf(t) + refunds).forEach {
            dao.upsert(it.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
        }
    }

    private suspend fun setTags(transactionId: String, wanted: List<String>, now: Long) {
        val current = tags.tagIdsOf(transactionId)
        current.filter { it !in wanted }.forEach { tags.untagEntry(transactionId, it, now) }
        wanted.filter { it !in current }.forEach { tags.tagEntry(transactionId, it, now) }
    }
}
