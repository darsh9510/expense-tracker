package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.core.database.dao.PersonDao
import com.darsh.expensetracker.core.database.dao.PersonWithBalance
import com.darsh.expensetracker.core.database.entity.PersonEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.splits.domain.People
import com.darsh.expensetracker.feature.splits.domain.PersonItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What the person screen fills in. */
data class PersonForm(
    val name: String,
    val phone: String = "",
    val contactKey: String? = null,
    val note: String = "",
)

/** People (spec 3.1). */
@Singleton
class PeopleRepository @Inject constructor(private val dao: PersonDao) {

    /** Everyone, archived included, with balances. */
    fun observeAll(): Flow<List<PersonItem>> = dao.observeAll().map { rows -> rows.map(::item) }

    /** The people pickers show: archived people left out, open balances first. */
    fun observePickable(): Flow<List<PersonItem>> = observeAll().map(People::ordered)

    suspend fun get(id: String): PersonItem? = observeAll().first().firstOrNull { it.id == id }

    /** "You already have a Rahul. Add another?", or null. */
    suspend fun sameNameWarning(name: String, exceptId: String? = null): String? =
        People.sameNameWarning(name, observeAll().first().filter { it.id != exceptId && !it.isArchived })

    /** Adds a person, or changes one when [id] is given. Fails with the reason when the name or number isn't usable. */
    suspend fun save(form: PersonForm, id: String? = null, now: Long = System.currentTimeMillis()): Result<String> {
        (People.nameError(form.name) ?: People.phoneError(form.phone))?.let { return Result.failure(IllegalArgumentException(it)) }
        val phone = People.normalisePhone(form.phone)
        val note = form.note.trim().ifEmpty { null }
        val old = id?.let { dao.get(it) }
        val row = old?.copy(
            name = form.name.trim(), phone = phone, contactKey = form.contactKey ?: old.contactKey.takeIf { phone == old.phone },
            note = note, updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: PersonEntity(
            id = id ?: UUID.randomUUID().toString(), createdAt = now, updatedAt = now,
            name = form.name.trim(), phone = phone, contactKey = form.contactKey, note = note, isArchived = false,
        )
        dao.upsert(row)
        return Result.success(row.id)
    }

    /** Hides a person from pickers; their history stays. Refused while they owe or are owed. */
    suspend fun archive(id: String, now: Long = System.currentTimeMillis()): Result<Unit> {
        val p = get(id) ?: return Result.success(Unit)
        People.archiveError(p)?.let { return Result.failure(IllegalStateException(it)) }
        setArchived(id, true, now)
        return Result.success(Unit)
    }

    suspend fun unarchive(id: String, now: Long = System.currentTimeMillis()) = setArchived(id, false, now)

    /** Deletes someone who has no entries. Anyone else can only be archived. */
    suspend fun delete(id: String, now: Long = System.currentTimeMillis()): Result<Unit> {
        val p = get(id) ?: return Result.success(Unit)
        if (!People.canDelete(p)) {
            return Result.failure(IllegalStateException("${p.name} has entries, so they can't be deleted. Archive them instead."))
        }
        val row = dao.get(id) ?: return Result.success(Unit)
        dao.upsert(row.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
        return Result.success(Unit)
    }

    private suspend fun setArchived(id: String, archived: Boolean, now: Long) {
        val row = dao.get(id) ?: return
        dao.upsert(row.copy(isArchived = archived, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    private fun item(r: PersonWithBalance) = PersonItem(
        id = r.person.id, name = r.person.name, phone = r.person.phone, note = r.person.note,
        isArchived = r.person.isArchived, balancePaise = r.balancePaise, entryCount = r.entryCount,
    )
}
