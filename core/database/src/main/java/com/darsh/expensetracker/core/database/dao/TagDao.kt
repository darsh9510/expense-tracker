package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.core.database.entity.TagEntity
import com.darsh.expensetracker.core.database.entity.TransactionTagEntity
import kotlinx.coroutines.flow.Flow

/** A tag with how many entries carry it (spec 2.3). */
data class TagWithCount(
    val id: String,
    val name: String,
    val color: String?,
    val taxSection: String?,
    val entryCount: Int,
)

/** Reads and writes the `tags` and `transaction_tags` tables (docs/DATABASE.md). */
@Dao
interface TagDao {

    @Query(
        """
        SELECT g.id, g.name, g.color, g.tax_section AS taxSection,
               (SELECT COUNT(*) FROM transaction_tags tt JOIN transactions t ON t.id = tt.transaction_id
                 WHERE tt.tag_id = g.id AND tt.is_deleted = 0 AND t.is_deleted = 0) AS entryCount
        FROM tags g
        WHERE g.is_deleted = 0
        ORDER BY g.name COLLATE NOCASE
        """,
    )
    fun observeAll(): Flow<List<TagWithCount>>

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun get(id: String): TagEntity?

    /** The live tag with this name, case ignored. */
    @Query("SELECT * FROM tags WHERE is_deleted = 0 AND name = :name COLLATE NOCASE LIMIT 1")
    suspend fun findByName(name: String): TagEntity?

    @Upsert
    suspend fun upsert(tag: TagEntity)

    @Upsert
    suspend fun upsertLink(link: TransactionTagEntity)

    /** The tag ids on one entry. */
    @Query("SELECT tag_id FROM transaction_tags WHERE transaction_id = :transactionId AND is_deleted = 0")
    suspend fun tagIdsOf(transactionId: String): List<String>

    @Query(
        """
        UPDATE transaction_tags SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING'
        WHERE tag_id = :tagId AND is_deleted = 0
        """,
    )
    suspend fun removeTagFromAllEntries(tagId: String, now: Long)

    /** Drops [fromId] from entries that already carry [intoId], so a merge leaves no duplicates. */
    @Query(
        """
        UPDATE transaction_tags SET is_deleted = 1, deleted_at = :now, updated_at = :now, sync_status = 'PENDING'
        WHERE tag_id = :fromId AND is_deleted = 0
          AND transaction_id IN (SELECT transaction_id FROM transaction_tags WHERE tag_id = :intoId AND is_deleted = 0)
        """,
    )
    suspend fun dropOverlap(fromId: String, intoId: String, now: Long)

    @Query(
        """
        UPDATE transaction_tags SET tag_id = :intoId, updated_at = :now, sync_status = 'PENDING'
        WHERE tag_id = :fromId AND is_deleted = 0
        """,
    )
    suspend fun repoint(fromId: String, intoId: String, now: Long)

    /** Deletes a tag and takes it off every entry. The entries themselves are untouched. */
    @Transaction
    suspend fun deleteTag(tag: TagEntity, now: Long) {
        removeTagFromAllEntries(tag.id, now)
        upsert(tag.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /** Moves every entry of [from] to [intoId] and removes [from], in one step. */
    @Transaction
    suspend fun merge(from: TagEntity, intoId: String, now: Long) {
        dropOverlap(from.id, intoId, now)
        repoint(from.id, intoId, now)
        upsert(from.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }
}
