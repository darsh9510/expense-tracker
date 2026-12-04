package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.CategoryEntity
import kotlinx.coroutines.flow.Flow

/** A category with how many entries use it (spec 2.2). */
data class CategoryWithCount(
    val id: String,
    val name: String,
    val kind: String,
    val parentId: String?,
    val icon: String,
    val color: String,
    val isArchived: Boolean,
    val sortOrder: Int,
    val entryCount: Int,
)

/** Reads and writes the `categories` table (docs/DATABASE.md). */
@Dao
interface CategoryDao {

    /** Every category that isn't deleted, archived ones included, with its entry count. */
    @Query(
        """
        SELECT c.id, c.name, c.kind, c.parent_id AS parentId, c.icon, c.color,
               c.is_archived AS isArchived, c.sort_order AS sortOrder,
               (SELECT COUNT(*) FROM transactions t
                 WHERE t.is_deleted = 0 AND (t.category_id = c.id OR t.subcategory_id = c.id)) AS entryCount
        FROM categories c
        WHERE c.is_deleted = 0
        ORDER BY c.sort_order, c.name
        """,
    )
    fun observeAll(): Flow<List<CategoryWithCount>>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun get(id: String): CategoryEntity?

    /** Counts every row ever written, deleted ones included, so the starting set is only made once. */
    @Query("SELECT COUNT(*) FROM categories")
    suspend fun countEver(): Int

    @Query(
        """
        SELECT COUNT(*) FROM categories
        WHERE is_deleted = 0 AND id != :exceptId AND kind = :kind AND parent_id IS :parentId
          AND TRIM(name) = TRIM(:name) COLLATE NOCASE
        """,
    )
    suspend fun countWithName(name: String, kind: String, parentId: String?, exceptId: String): Int

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM categories WHERE kind = :kind AND parent_id IS :parentId")
    suspend fun nextSortOrder(kind: String, parentId: String?): Int

    @Upsert
    suspend fun upsert(category: CategoryEntity)

    @Upsert
    suspend fun upsertAll(categories: List<CategoryEntity>)

    /** Points every entry in subcategory [subId] at its new parent, so reports follow the move. */
    @Query(
        """
        UPDATE transactions SET category_id = :newParentId, updated_at = :now, sync_status = 'PENDING'
        WHERE subcategory_id = :subId
        """,
    )
    suspend fun moveEntriesOfSubcategory(subId: String, newParentId: String, now: Long)

    /** Moves a subcategory and its entries in one step, so they can never disagree. */
    @Transaction
    suspend fun moveSubcategory(moved: CategoryEntity, now: Long) {
        upsert(moved)
        moveEntriesOfSubcategory(moved.id, moved.parentId!!, now)
    }

    /** Writes the starting set only if no category was ever written. Returns true if it wrote it. */
    @Transaction
    suspend fun insertStarterSetIfEmpty(rows: List<CategoryEntity>): Boolean {
        if (countEver() > 0) return false
        upsertAll(rows)
        return true
    }
}
