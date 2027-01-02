package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.accounts.moveOpeningDate
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.dao.TransactionDao
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.feature.splits.domain.DebtDirection
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.LedgerLine
import com.darsh.expensetracker.feature.splits.domain.Settle
import com.darsh.expensetracker.feature.splits.domain.SettleForm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Money between you and a person (type DEBT): settle ups (spec 3.8) and loans (spec 3.6).
 * The money moves an account; the ledger line moves the balance. Never spending or income.
 */
@Singleton
class DebtRepository @Inject constructor(
    private val dao: TransactionDao,
    private val accounts: AccountDao,
    private val ledger: LedgerRepository,
) {
    /** "Count it from" (spec 10.1): moves the accounts' opening dates back to [date]. */
    suspend fun moveOpeningDate(accountIds: List<String>, date: String) = accounts.moveOpeningDate(accountIds, date)

    /** Accounts that can take money: not archived. */
    fun observeAccounts(): Flow<List<AccountWithBalance>> = accounts.observeWithBalances().map { list -> list.filter { !it.isArchived } }

    /** A saved settle up or loan as its form, or null if it's gone or isn't one. */
    suspend fun loadSettle(id: String): SettleForm? {
        val t = dao.get(id)?.takeIf { it.type == TYPE && !it.isDeleted && it.personId != null } ?: return null
        return SettleForm(
            kind = kindOf(id) ?: LedgerKind.SETTLEMENT,
            eventId = ledger.linesOf(id).firstOrNull()?.eventId,
            personId = t.personId!!, direction = DebtDirection.valueOf(t.direction ?: "IN"),
            amountText = Money.formatList(t.amountPaise).filter { it.isDigit() || it == '.' },
            accountId = t.accountId, date = t.date, note = t.note.orEmpty(),
        )
    }

    /** What kind of debt an entry is (LOAN or SETTLEMENT), or null. */
    suspend fun kindOf(id: String): LedgerKind? = ledger.linesOf(id).firstOrNull()?.kind

    /** This settle up's own effect on the balance, so an edit can leave it out. */
    suspend fun ownEffect(id: String): Long = ledger.linesOf(id).filter { it.date <= java.time.LocalDate.now().toString() }.sumOf { it.amountPaise }

    /** Saves a new settle up or loan ([id] null) or changes one. Returns its id, or why it can't be saved. */
    suspend fun saveSettle(id: String?, form: SettleForm, now: Long = System.currentTimeMillis()): Result<String> {
        Settle.error(form)?.let { return Result.failure(IllegalArgumentException(it)) }
        val paise = com.darsh.expensetracker.core.common.AmountSum.paise(form.amountText)!!
        val note = form.note.trim().ifEmpty { null }
        val entry = save(id, form.personId, form.direction, paise, form.accountId, form.date, note, now)
        ledger.replace(entry, null, listOf(LedgerLine(form.personId, Settle.ledgerPaise(form.direction, paise), form.kind, form.date, note, form.eventId)), now)
        return Result.success(entry)
    }

    /** Moves a loan or settle up to Trash; its line stops counting. Restore it from Trash. */
    suspend fun moveToTrash(id: String, now: Long = System.currentTimeMillis()) {
        val t = dao.get(id) ?: return
        dao.upsert(t.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    private suspend fun save(
        id: String?, personId: String, direction: DebtDirection, paise: Long, accountId: String?, date: String, note: String?, now: Long,
    ): String {
        val before = id?.let { dao.get(it) }
        val entry = before?.copy(
            amountPaise = paise, mySharePaise = paise, date = date, accountId = accountId, note = note, direction = direction.name,
            personId = personId, updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: TransactionEntity(
            id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, type = TYPE, amountPaise = paise, mySharePaise = paise,
            date = date, time = null, accountId = accountId, toAccountId = null, categoryId = null, subcategoryId = null, note = note,
            direction = direction.name, personId = personId, paidByPersonId = null, refundOfId = null, recurringRuleId = null,
            subscriptionId = null, incomeSourceId = null, sipId = null,
        )
        dao.upsert(entry)
        return entry.id
    }

    companion object {
        const val TYPE = "DEBT"
    }
}
