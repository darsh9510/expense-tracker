package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.core.database.dao.SplitDao
import com.darsh.expensetracker.core.database.entity.SplitEntity
import com.darsh.expensetracker.core.database.entity.SplitShareEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.splits.domain.SplitMethod
import com.darsh.expensetracker.feature.splits.domain.SplitPart
import com.darsh.expensetracker.feature.splits.domain.SplitPlan
import com.darsh.expensetracker.feature.splits.domain.Splits
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Saves a split bill's split, its parts and its ledger lines together (specs 3.3 and 3.4). */
@Singleton
class SplitRepository @Inject constructor(private val dao: SplitDao, private val ledger: LedgerRepository) {

    /** The split of an entry, exactly as typed, or null. [paidBy] comes from the entry itself. */
    /** Each part of an entry's split as saved: (person id, or null for you; share in paise). Empty when not split. */
    suspend fun shares(transactionId: String): List<Pair<String?, Long>> {
        val split = dao.forEntry(transactionId) ?: return emptyList()
        return dao.sharesOf(split.id).map { it.personId to it.sharePaise }
    }

    suspend fun load(transactionId: String, paidBy: String?): SplitPlan? {
        val split = dao.forEntry(transactionId) ?: return null
        val parts = dao.sharesOf(split.id).map { SplitPart(it.personId, it.inputValue) }
        return SplitPlan(SplitMethod.from(split.method), parts, paidBy, split.eventId)
    }

    /**
     * Saves [plan] for a bill of [totalPaise] and writes its ledger lines. Returns your share.
     * Editing replaces the parts and updates the lines (spec 3.2). Call [Splits.error] first.
     */
    suspend fun save(transactionId: String, totalPaise: Long, plan: SplitPlan, date: String, note: String?, now: Long): Long {
        val old = dao.forEntry(transactionId)
        val split = old?.copy(method = plan.method.name, eventId = plan.eventId, updatedAt = now, syncStatus = SyncStatus.PENDING)
            ?: SplitEntity(id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, transactionId = transactionId, method = plan.method.name, eventId = plan.eventId)
        dao.upsert(split)
        if (old != null) dao.removeShares(split.id, now)
        val amounts = Splits.amounts(totalPaise, plan)
        // created_at keeps the typed order: you first, then the people as picked.
        dao.upsertShares(
            plan.parts.mapIndexed { i, part ->
                SplitShareEntity(
                    id = UUID.randomUUID().toString(), createdAt = now + i, updatedAt = now, splitId = split.id,
                    personId = part.personId, inputValue = part.value, sharePaise = amounts[i],
                )
            },
        )
        ledger.replace(transactionId, split.id, Splits.lines(totalPaise, plan, date, note), now)
        return Splits.myShare(totalPaise, plan)
    }

    /**
     * A refund of a split bill, split the same way (spec 3.3). Writes the refund's ledger lines
     * and returns your part, which is all that lowers your spending.
     */
    suspend fun saveRefund(refundId: String, refundPaise: Long, billId: String, billPaise: Long, bill: SplitPlan, date: String, note: String?, now: Long): Long {
        val (mine, lines) = Splits.refund(refundPaise, billPaise, bill, date, note)
        ledger.replace(refundId, dao.forEntry(billId)?.id, lines, now)
        return mine
    }

    /** Takes the split off an entry: its parts and ledger lines go too. */
    suspend fun remove(transactionId: String, now: Long) {
        dao.forEntry(transactionId)?.let {
            dao.removeShares(it.id, now)
            dao.remove(it.id, now)
        }
        ledger.replace(transactionId, null, emptyList(), now)
    }
}
