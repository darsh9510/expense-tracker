package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.database.dao.TagDao
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.entity.TagEntity
import com.darsh.expensetracker.core.database.entity.TransactionTagEntity
import com.darsh.expensetracker.feature.transactions.domain.TagItem
import com.darsh.expensetracker.feature.transactions.domain.TagRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Where tags are read and saved (spec 2.3). */
@Singleton
class TagRepository @Inject constructor(private val dao: TagDao) {

    fun observe(): Flow<List<TagItem>> = dao.observeAll().map { rows ->
        rows.map { TagItem(it.id, it.name, it.color, it.taxSection == TagRules.SECTION_80C, it.entryCount) }
    }

    /**
     * The tag for typed text: the existing one if the name matches (case and spaces ignored),
     * otherwise a new one. Returns null for empty text.
     */
    suspend fun findOrCreate(typed: String, now: Long = System.currentTimeMillis()): String? {
        val name = TagRules.clean(typed)
        if (name.isEmpty()) return null
        dao.findByName(name)?.let { return it.id }
        val tag = TagEntity(id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, name = name, color = null, taxSection = null)
        dao.upsert(tag)
        return tag.id
    }

    /** Puts a tag on an entry. Does nothing if it's already there. */
    suspend fun tagEntry(transactionId: String, tagId: String, now: Long = System.currentTimeMillis()) {
        val existing = dao.getLink(transactionId, tagId)
        if (existing != null) {
            // Only one row per entry and tag is allowed, so a removed tag is brought back rather than added again.
            if (existing.isDeleted) {
                dao.upsertLink(existing.copy(isDeleted = false, deletedAt = null, updatedAt = now, syncStatus = SyncStatus.PENDING))
            }
            return
        }
        dao.upsertLink(
            TransactionTagEntity(id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, transactionId = transactionId, tagId = tagId),
        )
    }

    /** Takes a tag off an entry. Neither the tag nor the entry is deleted. */
    suspend fun untagEntry(transactionId: String, tagId: String, now: Long = System.currentTimeMillis()) {
        val link = dao.getLink(transactionId, tagId) ?: return
        if (link.isDeleted) return
        dao.upsertLink(link.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    suspend fun tagIdsOf(transactionId: String): List<String> = dao.tagIdsOf(transactionId)

    /** Renames, recolours or marks a tag as 80C. Returns null when saved, or the error to show. */
    suspend fun update(id: String, name: String, color: String?, is80C: Boolean, now: Long = System.currentTimeMillis()): String? {
        val tag = dao.get(id) ?: return "That tag no longer exists."
        TagRules.nameError(name, observe().first(), exceptId = id)?.let { return it }
        dao.upsert(
            tag.copy(
                name = TagRules.clean(name), color = color, taxSection = if (is80C) TagRules.SECTION_80C else null,
                updatedAt = now, syncStatus = SyncStatus.PENDING,
            ),
        )
        return null
    }

    /** Deletes a tag. Its entries stay; they just lose the tag. */
    suspend fun delete(id: String, now: Long = System.currentTimeMillis()) {
        val tag = dao.get(id) ?: return
        dao.deleteTag(tag, now)
    }

    /** Merges tag [fromId] into [intoId]: every entry moves to [intoId], with no duplicates, and [fromId] goes. */
    suspend fun merge(fromId: String, intoId: String, now: Long = System.currentTimeMillis()) {
        if (fromId == intoId) return
        val from = dao.get(fromId) ?: return
        if (dao.get(intoId)?.isDeleted != false) return
        dao.merge(from, intoId, now)
    }
}
