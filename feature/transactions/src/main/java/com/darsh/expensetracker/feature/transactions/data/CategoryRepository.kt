package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.database.dao.CategoryDao
import com.darsh.expensetracker.core.database.dao.CategoryWithCount
import com.darsh.expensetracker.core.database.entity.CategoryEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules
import com.darsh.expensetracker.feature.transactions.domain.StarterCategories
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Where categories are read and saved (spec 2.2). Screens never talk to the database directly. */
@Singleton
class CategoryRepository @Inject constructor(private val dao: CategoryDao) {

    private val seedLock = Mutex()

    /** Every category, archived ones included. */
    fun observe(): Flow<List<CategoryItem>> = dao.observeAll().map { rows -> rows.map { it.toItem() } }

    private suspend fun all(): List<CategoryItem> = observe().first()

    /** Creates the starting set on first launch. Safe to call every launch. */
    suspend fun ensureStarterSet(now: Long = System.currentTimeMillis()) = seedLock.withLock {
        val rows = StarterCategories.all.flatMapIndexed { index, c ->
            // Starter categories count as never edited (updated_at 0), so on a phone that restores from
            // the cloud, the copies you edited on your old phone always win (spec 7.6).
            listOf(entity(c.id, c.name, c.kind, null, c.icon, c.color, index, now, updatedAt = 0)) +
                c.subcategories.mapIndexed { subIndex, (subId, subName) ->
                    entity(subId, subName, c.kind, c.id, c.icon, c.color, subIndex, now, updatedAt = 0)
                }
        }
        dao.insertStarterSetIfEmpty(rows)
    }

    /** An error to show for this name, or null if it can be saved. */
    suspend fun nameError(name: String, kind: CategoryKind, parentId: String?, exceptId: String?): String? {
        val siblings = all().filter { it.kind == kind && it.parentId == parentId }
        return CategoryRules.nameError(name, siblings, exceptId)
    }

    /**
     * Adds a new category, or a subcategory under [parentId], from inside an entry (D-42), and hands back
     * its id so the entry can pick it. A subcategory takes its parent's icon and colour. Same name rules as Categories.
     */
    suspend fun create(
        name: String,
        kind: CategoryKind,
        parentId: String?,
        icon: String = "Category",
        color: String = "#455A64",
        now: Long = System.currentTimeMillis(),
    ): Result<String> {
        val parent = parentId?.let { dao.get(it) ?: return Result.failure(IllegalArgumentException("That category no longer exists.")) }
        if (parent?.parentId != null) return Result.failure(IllegalArgumentException("A subcategory can't have subcategories of its own."))
        val realKind = parent?.let { CategoryKind.from(it.kind) } ?: kind
        nameError(name, realKind, parentId, null)?.let { return Result.failure(IllegalArgumentException(it)) }
        val id = UUID.randomUUID().toString()
        dao.upsert(entity(id, name.trim(), realKind, parentId, parent?.icon ?: icon, parent?.color ?: color, dao.nextSortOrder(realKind.name, parentId), now))
        return Result.success(id)
    }

    /**
     * Saves a new category (id null) or changes an existing one's name, icon and colour.
     * Returns null when saved, or the error to show.
     */
    suspend fun save(
        id: String?,
        name: String,
        kind: CategoryKind,
        parentId: String?,
        icon: String,
        color: String,
        now: Long = System.currentTimeMillis(),
    ): String? {
        if (parentId != null) {
            val parent = dao.get(parentId) ?: return "That category no longer exists."
            if (parent.parentId != null) return "A subcategory can't have subcategories of its own."
        }
        val existing = id?.let { dao.get(it) }
        val effectiveKind = existing?.let { CategoryKind.from(it.kind) } ?: kind
        val effectiveParent = existing?.parentId ?: parentId
        nameError(name, effectiveKind, effectiveParent, id)?.let { return it }
        val trimmed = name.trim()
        val saved = existing?.copy(
            name = trimmed, icon = icon, color = color, updatedAt = now, syncStatus = SyncStatus.PENDING,
        ) ?: entity(
            UUID.randomUUID().toString(), trimmed, kind, parentId, icon, color,
            dao.nextSortOrder(kind.name, parentId), now,
        )
        dao.upsert(saved)
        return null
    }

    suspend fun setArchived(id: String, archived: Boolean, now: Long = System.currentTimeMillis()) {
        val c = dao.get(id) ?: return
        dao.upsert(c.copy(isArchived = archived, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /**
     * Moves a subcategory under another category of the same kind. Its entries move with it,
     * so reports count them under the new parent. Returns null when moved, or the error to show.
     */
    suspend fun moveSubcategory(id: String, newParentId: String, now: Long = System.currentTimeMillis()): String? {
        val sub = dao.get(id) ?: return "That category no longer exists."
        val items = all()
        val subItem = items.firstOrNull { it.id == id } ?: return "That category no longer exists."
        if (CategoryRules.moveTargets(subItem, items).none { it.id == newParentId }) return "It can't move there."
        val clash = CategoryRules.nameError(sub.name, items.filter { it.parentId == newParentId })
        if (clash != null) return "\"${sub.name}\" already exists there."
        val moved = sub.copy(
            parentId = newParentId, sortOrder = dao.nextSortOrder(sub.kind, newParentId),
            updatedAt = now, syncStatus = SyncStatus.PENDING,
        )
        dao.moveSubcategory(moved, now)
        return null
    }

    /** Deletes a category nothing uses. Salary is never deleted. Returns false if refused. */
    suspend fun delete(id: String, now: Long = System.currentTimeMillis()): Boolean {
        val items = all()
        val item = items.firstOrNull { it.id == id } ?: return false
        if (!CategoryRules.canDelete(item, items)) return false
        val c = dao.get(id) ?: return false
        dao.upsert(c.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
        return true
    }

    /** Moves a category one place up or down among its siblings. */
    suspend fun move(id: String, up: Boolean, now: Long = System.currentTimeMillis()) {
        val items = all()
        val item = items.firstOrNull { it.id == id } ?: return
        val siblings = items.filter { it.kind == item.kind && it.parentId == item.parentId }
            .sortedWith(compareBy({ it.sortOrder }, { it.name }))
            .map { it.id }
        val reordered = CategoryRules.move(siblings, id, up)
        if (reordered == siblings) return
        val updated = reordered.mapIndexedNotNull { index, categoryId ->
            dao.get(categoryId)?.takeIf { it.sortOrder != index }
                ?.copy(sortOrder = index, updatedAt = now, syncStatus = SyncStatus.PENDING)
        }
        dao.upsertAll(updated)
    }

    private fun entity(
        id: String, name: String, kind: CategoryKind, parentId: String?, icon: String, color: String, order: Int, now: Long,
        updatedAt: Long = now,
    ) = CategoryEntity(
        id = id, createdAt = now, updatedAt = updatedAt, name = name, kind = kind.name, parentId = parentId,
        icon = icon, color = color, isArchived = false, sortOrder = order,
    )

    private fun CategoryWithCount.toItem() = CategoryItem(
        id, name, CategoryKind.from(kind), parentId, icon, color, isArchived, sortOrder, entryCount,
    )
}
