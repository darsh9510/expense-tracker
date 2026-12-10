package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.core.database.dao.LedgerDao
import com.darsh.expensetracker.core.database.entity.LedgerEntryEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.splits.domain.HistoryItem
import com.darsh.expensetracker.feature.splits.domain.HistoryLine
import com.darsh.expensetracker.feature.splits.domain.Ledger
import com.darsh.expensetracker.feature.splits.domain.LedgerKind
import com.darsh.expensetracker.feature.splits.domain.LedgerLine
import com.darsh.expensetracker.feature.splits.domain.PersonHistory
import com.darsh.expensetracker.feature.splits.domain.SavedLine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The single "who owes whom" table (spec 3.2). Splits, loans and settle ups write their lines
 * here through [replace]. Trash needs nothing here: a line whose entry is in Trash doesn't count,
 * and counts again when the entry is restored.
 */
@Singleton
class LedgerRepository @Inject constructor(private val dao: LedgerDao) {

    /** Makes [transactionId]'s lines exactly [lines]: changed ones updated, new ones added, the rest removed. */
    suspend fun replace(transactionId: String, splitId: String?, lines: List<LedgerLine>, now: Long = System.currentTimeMillis()) {
        val rows = dao.forEntry(transactionId)
        val change = Ledger.plan(rows.map { SavedLine(it.id, it.toLine()) }, lines)
        val byId = rows.associateBy { it.id }
        val updated = change.update.map { (id, l) ->
            byId.getValue(id).copy(
                amountPaise = l.amountPaise, date = l.date, note = l.note, eventId = l.eventId, splitId = splitId,
                updatedAt = now, syncStatus = SyncStatus.PENDING,
            )
        }
        val added = change.insert.map { l ->
            LedgerEntryEntity(
                id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, personId = l.personId,
                amountPaise = l.amountPaise, kind = l.kind.name, date = l.date, transactionId = transactionId,
                splitId = splitId, eventId = l.eventId, note = l.note,
            )
        }
        if (updated.isNotEmpty() || added.isNotEmpty()) dao.upsert(updated + added)
        if (change.remove.isNotEmpty()) dao.remove(change.remove, now)
    }

    /** An entry's current lines. */
    suspend fun linesOf(transactionId: String): List<LedgerLine> = dao.forEntry(transactionId).map { it.toLine() }

    /** A person's lines that count, newest first. */
    fun observeForPerson(personId: String): Flow<List<LedgerLine>> = dao.observeForPerson(personId).map { rows -> rows.map { it.toLine() } }

    /** A person's history, newest first, with the balance after each line (spec 3.7). */
    fun observeHistory(personId: String): Flow<List<HistoryItem>> = dao.observeHistory(personId).map { rows ->
        PersonHistory.items(
            rows.map {
                HistoryLine(
                    id = it.id, amountPaise = it.amountPaise, kind = LedgerKind.valueOf(it.kind), date = it.date,
                    transactionId = it.transactionId, what = it.note ?: it.entryNote ?: it.categoryName,
                    eventName = it.eventName, entryType = it.entryType, categoryName = it.categoryName, eventId = it.eventId,
                    subcategoryName = it.subcategoryName,
                )
            },
        )
    }

    private fun LedgerEntryEntity.toLine() = LedgerLine(personId, amountPaise, LedgerKind.valueOf(kind), date, note, eventId)
}
