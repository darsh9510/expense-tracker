package com.darsh.expensetracker.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.darsh.expensetracker.core.database.entity.SettingEntity
import kotlinx.coroutines.flow.Flow

/** Reads and writes the `settings` table (docs/DATABASE.md section 10). */
@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE `key` = :key AND is_deleted = 0 LIMIT 1")
    suspend fun get(key: String): SettingEntity?

    @Query("SELECT * FROM settings WHERE `key` = :key AND is_deleted = 0 LIMIT 1")
    fun observe(key: String): Flow<SettingEntity?>

    @Upsert
    suspend fun upsert(setting: SettingEntity)
}
