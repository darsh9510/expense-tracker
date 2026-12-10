package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.core.database.dao.EventBillRow
import com.darsh.expensetracker.core.database.dao.EventDao
import com.darsh.expensetracker.core.database.entity.EventEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.splits.domain.EntryTrash
import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.EventPerson
import com.darsh.expensetracker.feature.splits.domain.EventSummary
import com.darsh.expensetracker.feature.splits.domain.Events
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What the event screen fills in. */
data class EventForm(val name: String = "", val startDate: String? = null, val endDate: String? = null, val note: String = "")

/** Events such as "Goa trip" (spec 3.5). */
@Singleton
class EventRepository @Inject constructor(private val dao: EventDao, private val trash: EntryTrash) {

    /** Every event, archived included. */
    fun observeAll(): Flow<List<EventItem>> = dao.observeAll().map { rows ->
        rows.map { EventItem(it.id, it.name, it.startDate, it.endDate, it.note, it.isArchived) }
    }

    suspend fun get(id: String): EventItem? = observeAll().first().firstOrNull { it.id == id }

    /** The event's totals and each person's share and balance for it. */
    fun observeSummary(id: String): Flow<EventSummary> = combine(dao.observeBills(id), dao.observePeople(id)) { bills, people ->
        Events.summary(bills.map { it.amountPaise to it.mySharePaise }, people.map { EventPerson(it.personId, it.name, it.sharePaise, it.balancePaise) })
    }

    fun observeBills(id: String): Flow<List<EventBillRow>> = dao.observeBills(id)

    /** Adds an event, or changes one when [id] is given. Fails with the reason when the form isn't usable. */
    suspend fun save(form: EventForm, id: String? = null, now: Long = System.currentTimeMillis()): Result<String> {
        (Events.nameError(form.name) ?: Events.datesError(form.startDate, form.endDate))?.let { return Result.failure(IllegalArgumentException(it)) }
        val old = id?.let { dao.get(it) }
        val note = form.note.trim().ifEmpty { null }
        val row = old?.copy(
            name = form.name.trim(), startDate = form.startDate, endDate = form.endDate, note = note, updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: EventEntity(
            id = id ?: UUID.randomUUID().toString(), createdAt = now, updatedAt = now, name = form.name.trim(),
            startDate = form.startDate, endDate = form.endDate, note = note, isArchived = false,
        )
        dao.upsert(row)
        return Result.success(row.id)
    }

    /** Archived events leave the pickers; their bills and balances stay. */
    suspend fun setArchived(id: String, archived: Boolean, now: Long = System.currentTimeMillis()) {
        val row = dao.get(id) ?: return
        dao.upsert(row.copy(isArchived = archived, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /** How many entries (bills, loans, settle ups) are marked with the event, not counting Trash. */
    suspend fun entryCount(id: String): Int = dao.entryIds(id).size

    /**
     * Deletes the event (D-45). Its entries lose the event either way. With [alsoEntries] they move to
     * Trash too, where they can still be brought back (without the event); otherwise they stay as they are.
     */
    suspend fun delete(id: String, alsoEntries: Boolean, now: Long = System.currentTimeMillis()) {
        val row = dao.get(id) ?: return
        val ids = dao.entryIds(id)
        if (alsoEntries && ids.isNotEmpty()) trash.moveToTrash(ids)
        dao.unlinkSplits(id, now)
        dao.unlinkLedger(id, now)
        dao.upsert(row.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }
}
