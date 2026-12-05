package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.ReminderEntity

/** Reads and writes the `reminders` table (docs/DATABASE.md section 10, spec 4.1). */
@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE is_deleted = 0")
    suspend fun all(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: String): ReminderEntity?

    @Upsert
    suspend fun upsert(rows: List<ReminderEntity>)
}
