package com.darsh.expensetracker.feature.splits.data

import com.darsh.expensetracker.core.common.ChasePerson
import com.darsh.expensetracker.core.common.ChaseReminders
import com.darsh.expensetracker.core.common.PlannedReminder
import com.darsh.expensetracker.core.common.ReminderSource
import com.darsh.expensetracker.core.database.SettingsStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * "Remind me to chase" (spec 14.4): the day for each person, kept in the synced `chase_reminders` setting, and handed
 * to the 9 AM reminder system. A person who settled up, was archived or removed loses their reminder.
 */
@Singleton
class ChaseRepository @Inject constructor(
    private val settings: SettingsStore,
    private val people: PeopleRepository,
) : ReminderSource {
    private val lock = Mutex()

    fun observe(): Flow<Map<String, LocalDate>> = settings.observeString(SettingsStore.Key.ChaseReminders).map(ChaseReminders::decode)

    private suspend fun change(edit: (Map<String, LocalDate>) -> Map<String, LocalDate>) = lock.withLock {
        val now = ChaseReminders.decode(settings.getString(SettingsStore.Key.ChaseReminders))
        val next = edit(now)
        if (next != now) settings.set(SettingsStore.Key.ChaseReminders, ChaseReminders.encode(next))
    }

    suspend fun set(personId: String, day: LocalDate) = change { ChaseReminders.set(it, personId, day) }

    suspend fun remove(personId: String) = change { ChaseReminders.remove(it, personId) }

    /** "Later" on the notification: again in 3 days. */
    suspend fun later(personId: String, today: LocalDate = LocalDate.now()) = change { ChaseReminders.later(it, personId, today) }

    private suspend fun chasePeople() = people.observeAll().first().map { ChasePerson(it.id, it.name, it.balancePaise, it.isArchived) }

    override suspend fun planned(now: Long, zone: ZoneId): List<PlannedReminder> {
        val list = chasePeople()
        // Settled up, archived or removed: the reminder is dropped for good, so it can't come back later.
        change { ChaseReminders.kept(it, list) }
        return ChaseReminders.plan(observe().first(), list, zone)
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface ChaseReminderModule {
    @Binds @IntoSet fun chaseReminders(source: ChaseRepository): ReminderSource
}
