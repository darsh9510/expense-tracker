package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.database.dao.TemplateDao
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.entity.TemplateEntity
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.TemplateItem
import com.darsh.expensetracker.feature.transactions.domain.Templates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Quick templates (spec 2.8). */
@Singleton
class TemplateRepository @Inject constructor(private val dao: TemplateDao) {

    /** Live templates, most used first. */
    fun observe(): Flow<List<TemplateItem>> = dao.observeAll().map { rows ->
        Templates.ordered(rows.map { TemplateItem(it.id, it.name, DraftCodec.decode(it.entry), it.useCount, it.sortOrder) })
    }

    suspend fun nameError(name: String, exceptId: String? = null): String? =
        Templates.nameError(name, observe().first().filter { it.id != exceptId }.map { it.name })

    /** Saves a new template. Fails with the reason when the name isn't allowed. */
    suspend fun create(name: String, draft: EntryDraft, now: Long = System.currentTimeMillis()): Result<String> {
        nameError(name)?.let { return Result.failure(IllegalArgumentException(it)) }
        val id = UUID.randomUUID().toString()
        dao.upsert(
            TemplateEntity(
                id = id, createdAt = now, updatedAt = now, name = name.trim(), entry = DraftCodec.encode(draft),
                useCount = 0, sortOrder = dao.nextSortOrder(),
            ),
        )
        return Result.success(id)
    }

    /** One template, or null if it's gone. */
    suspend fun get(id: String): TemplateItem? = dao.get(id)?.takeIf { !it.isDeleted }?.let {
        TemplateItem(it.id, it.name, DraftCodec.decode(it.entry), it.useCount, it.sortOrder)
    }

    /** Changes a template's name and what it fills in (spec 12.4). Fails with the reason when the name isn't allowed. */
    suspend fun update(id: String, name: String, draft: EntryDraft, now: Long = System.currentTimeMillis()): Result<Unit> {
        nameError(name, exceptId = id)?.let { return Result.failure(IllegalArgumentException(it)) }
        val t = dao.get(id) ?: return Result.failure(IllegalArgumentException("This template was deleted."))
        dao.upsert(t.copy(name = name.trim(), entry = DraftCodec.encode(draft), updatedAt = now, syncStatus = SyncStatus.PENDING))
        return Result.success(Unit)
    }

    suspend fun rename(id: String, name: String, now: Long = System.currentTimeMillis()): Result<Unit> {
        nameError(name, exceptId = id)?.let { return Result.failure(IllegalArgumentException(it)) }
        val t = dao.get(id) ?: return Result.success(Unit)
        dao.upsert(t.copy(name = name.trim(), updatedAt = now, syncStatus = SyncStatus.PENDING))
        return Result.success(Unit)
    }

    /** Removes a template. Entries made from it stay. */
    suspend fun delete(id: String, now: Long = System.currentTimeMillis()) {
        val t = dao.get(id) ?: return
        dao.upsert(t.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    suspend fun countUse(id: String, now: Long = System.currentTimeMillis()) = dao.countUse(id, now)
}
