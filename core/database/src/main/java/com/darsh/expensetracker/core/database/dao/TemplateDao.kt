package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.TemplateEntity
import kotlinx.coroutines.flow.Flow

/** Quick templates (spec 2.8). */
@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates WHERE is_deleted = 0 ORDER BY use_count DESC, sort_order, created_at")
    fun observeAll(): Flow<List<TemplateEntity>>

    @Query("SELECT * FROM templates WHERE id = :id")
    suspend fun get(id: String): TemplateEntity?

    @Query("SELECT COALESCE(MAX(sort_order), -1) + 1 FROM templates")
    suspend fun nextSortOrder(): Int

    @Upsert
    suspend fun upsert(template: TemplateEntity)

    /** Counts one more use, so favourites come first. */
    @Query("UPDATE templates SET use_count = use_count + 1, updated_at = :now, sync_status = 'PENDING' WHERE id = :id")
    suspend fun countUse(id: String, now: Long)
}
