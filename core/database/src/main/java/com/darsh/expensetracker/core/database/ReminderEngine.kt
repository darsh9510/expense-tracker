package com.darsh.expensetracker.core.database

import androidx.room.withTransaction
import com.darsh.expensetracker.core.common.DailyTask
import com.darsh.expensetracker.core.common.Notice
import com.darsh.expensetracker.core.common.ReminderRow
import com.darsh.expensetracker.core.common.ReminderSource
import com.darsh.expensetracker.core.common.Reminders
import com.darsh.expensetracker.core.database.entity.ReminderEntity
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.Multibinds
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

/**
 * The reminder system (spec 4.1). Each run asks every feature for its reminders, shows the ones that are due,
 * and saves when each one last showed so nothing repeats.
 */
class ReminderEngine @Inject constructor(
    private val db: AppDatabase,
    private val sources: Set<@JvmSuppressWildcards ReminderSource>,
    private val tasks: Set<@JvmSuppressWildcards DailyTask> = emptySet(),
) {
    /** Returns what to show now. Safe to run as often as you like. */
    suspend fun runDue(now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): List<Notice> {
        // Budget alerts and other monthly checks follow the month start day (spec 18.1), which a background run may not have read yet.
        db.settingsDao().get(SettingsStore.Key.MonthStartDay.key)?.value?.toIntOrNull()?.let { com.darsh.expensetracker.core.common.PayMonth.setDay(it) }
        val done = tasks.flatMap { it.run(now, zone) }
        val planned = sources.flatMap { it.planned(now, zone) }
        val dao = db.reminderDao()
        return db.withTransaction {
            val saved = dao.all()
            val byId = saved.associateBy { it.id }
            val run = Reminders.run(saved.map { it.toRow() }, planned, now) { UUID.randomUUID().toString() }
            dao.upsert(run.upserts.map { it.toEntity(byId[it.id], now) })
            done + run.toShow.map { it.notice }
        }
    }
}

private fun ReminderEntity.toRow() = ReminderRow(id, kind, refId.orEmpty(), nextFireAt, lastFiredAt, isEnabled)

private fun ReminderRow.toEntity(old: ReminderEntity?, now: Long) = ReminderEntity(
    id = id,
    createdAt = old?.createdAt ?: now,
    updatedAt = now,
    kind = kind,
    refId = key,
    nextFireAt = nextFireAt,
    lastFiredAt = lastFiredAt,
    isEnabled = enabled,
)

/** Features add their reminders to this set with @IntoSet. It is empty until one does. */
@Module
@InstallIn(SingletonComponent::class)
interface ReminderSourcesModule {
    @Multibinds
    fun reminderSources(): Set<ReminderSource>

    @Multibinds
    fun dailyTasks(): Set<DailyTask>

    /** Things coming up in the next 30 days (spec 6.4). */
    @Multibinds
    fun upcomingSources(): Set<com.darsh.expensetracker.core.common.UpcomingSource>
}
