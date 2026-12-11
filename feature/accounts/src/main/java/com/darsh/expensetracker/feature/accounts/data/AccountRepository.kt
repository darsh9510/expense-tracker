package com.darsh.expensetracker.feature.accounts.data

import com.darsh.expensetracker.core.database.accounts.moveOpeningDate
import com.darsh.expensetracker.core.database.dao.AccountDao
import com.darsh.expensetracker.core.database.dao.EarlyEntry
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.AccountEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.accounts.domain.AccountType
import com.darsh.expensetracker.feature.accounts.domain.Reorder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Where accounts are read and saved. Screens never talk to the database directly. */
@Singleton
class AccountRepository @Inject constructor(private val dao: AccountDao) {

    fun observe(): Flow<List<AccountWithBalance>> = dao.observeWithBalances()

    suspend fun get(id: String): AccountEntity? = dao.get(id)

    suspend fun isNameTaken(name: String, exceptId: String?): Boolean = dao.countWithName(name.trim(), exceptId ?: "") > 0

    /** Saves a new account (id null) or changes an existing one. Returns its id. */
    suspend fun save(
        id: String?,
        name: String,
        type: AccountType,
        icon: String,
        color: String,
        openingBalancePaise: Long,
        openingDate: String,
        now: Long = System.currentTimeMillis(),
    ): String {
        val existing = id?.let { dao.get(it) }
        val saved = existing?.copy(
            name = name, type = type.name, icon = icon, color = color,
            openingBalancePaise = openingBalancePaise, openingDate = openingDate,
            updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: AccountEntity(
            id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now,
            name = name, type = type.name, icon = icon, color = color,
            openingBalancePaise = openingBalancePaise, openingDate = openingDate,
            includeInNetWorth = true, isArchived = false, sortOrder = dao.nextSortOrder(),
        )
        dao.upsert(saved)
        return saved.id
    }

    /** Live entries on [id] dated before [date], oldest first (spec 10.1). */
    suspend fun entriesBefore(id: String, date: String): List<EarlyEntry> = dao.entriesBefore(id, date)

    /** "Count them from" (spec 10.1): moves the opening date back; the opening balance stays the same. */
    suspend fun moveOpeningDate(id: String, date: String) = dao.moveOpeningDate(listOf(id), date)

    suspend fun setArchived(id: String, archived: Boolean, now: Long = System.currentTimeMillis()) {
        val a = dao.get(id) ?: return
        dao.upsert(a.copy(isArchived = archived, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /** Only an account with no entries can be deleted (spec 2.1). Returns false if it has entries. */
    suspend fun delete(id: String, now: Long = System.currentTimeMillis()): Boolean {
        val row = dao.observeWithBalances().first().firstOrNull { it.id == id } ?: return false
        if (row.entryCount > 0) return false
        val a = dao.get(id) ?: return false
        dao.upsert(a.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
        return true
    }

    suspend fun move(id: String, up: Boolean, now: Long = System.currentTimeMillis()) {
        val ids = dao.observeWithBalances().first().map { it.id }
        val reordered = Reorder.move(ids, id, up)
        if (reordered == ids) return
        val updated = reordered.mapIndexedNotNull { index, accountId ->
            dao.get(accountId)?.takeIf { it.sortOrder != index }
                ?.copy(sortOrder = index, updatedAt = now, syncStatus = SyncStatus.PENDING)
        }
        dao.upsertAll(updated)
    }
}
