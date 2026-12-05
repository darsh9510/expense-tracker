package com.darsh.expensetracker.core.database

import com.darsh.expensetracker.core.database.dao.SettingsDao
import com.darsh.expensetracker.core.database.entity.SettingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Typed access to the `settings` table. Each setting has a default, so a fresh install
 * behaves correctly before anything is saved.
 */
@Singleton
class SettingsStore @Inject constructor(private val dao: SettingsDao) {

    /** Every setting the app uses, with its default and whether it stays on this phone. */
    enum class Key(val key: String, val default: String, val scope: String) {
        AppLockEnabled("app_lock_enabled", "true", DEVICE),
        AppLockTimeoutSeconds("app_lock_timeout_seconds", "60", DEVICE),
        DevShowUnfinished("dev_show_unfinished", "false", DEVICE),
        /** The account picked on the last saved entry, preselected next time (spec 2.4). */
        LastEntryAccountId("last_entry_account_id", "", DEVICE),
        /** The day of the month to remind you to log your allowance, or empty for off (spec 4.8). */
        AllowanceReminderDay("allowance_reminder_day", "", SYNCED),
    }

    fun observeBoolean(key: Key): Flow<Boolean> = dao.observe(key.key).map { (it?.value ?: key.default).toBoolean() }

    suspend fun getBoolean(key: Key): Boolean = (dao.get(key.key)?.value ?: key.default).toBoolean()

    suspend fun getString(key: Key): String = dao.get(key.key)?.value ?: key.default

    suspend fun getLong(key: Key): Long = (dao.get(key.key)?.value ?: key.default).toLongOrNull() ?: key.default.toLong()

    suspend fun set(key: Key, value: String, now: Long = System.currentTimeMillis()) {
        val existing = dao.get(key.key)
        dao.upsert(
            existing?.copy(value = value, updatedAt = now)
                ?: SettingEntity(
                    id = UUID.randomUUID().toString(),
                    createdAt = now,
                    updatedAt = now,
                    key = key.key,
                    value = value,
                    scope = key.scope,
                ),
        )
    }

    private companion object {
        const val DEVICE = "DEVICE"
        const val SYNCED = "SYNCED"
    }
}
