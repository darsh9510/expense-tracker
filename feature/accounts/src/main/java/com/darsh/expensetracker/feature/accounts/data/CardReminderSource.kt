package com.darsh.expensetracker.feature.accounts.data

import com.darsh.expensetracker.core.common.CardReminders
import com.darsh.expensetracker.core.common.PlannedReminder
import com.darsh.expensetracker.core.common.ReminderSource
import com.darsh.expensetracker.core.database.CreditCardStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

/** Card due reminders (spec 4.3), handed to the reminder system of spec 4.1. Archived cards get none. */
class CardReminderSource @Inject constructor(private val cards: CreditCardStore) : ReminderSource {
    override suspend fun planned(now: Long, zone: ZoneId): List<PlannedReminder> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return cards.current(today).values
            .filter { !it.account.isArchived }
            .flatMap { v ->
                val days = v.card.reminderDaysBefore.takeIf { it >= 0 }
                CardReminders.plan(v.account.id, v.account.name, v.status, days, today, zone)
            }
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface CardReminderModule {
    @Binds
    @IntoSet
    fun cardReminders(source: CardReminderSource): ReminderSource
}
