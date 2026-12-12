package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.database.dao.RecurringDao
import com.darsh.expensetracker.core.database.entity.RecurringRuleEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.Frequency
import com.darsh.expensetracker.feature.transactions.domain.Recurring
import com.darsh.expensetracker.feature.transactions.domain.RecurringMode
import com.darsh.expensetracker.feature.transactions.domain.RecurringRule
import com.darsh.expensetracker.feature.transactions.domain.Templates
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** A "Remind me" rule that is due, or an automatic one that couldn't be added: shown as a notification. */
data class DueReminder(val ruleId: String, val name: String, val date: String, val couldNotAdd: Boolean)

/** Recurring rules and the daily job that makes their entries (spec 2.7). */
@Singleton
class RecurringRepository @Inject constructor(
    private val dao: RecurringDao,
    private val entries: EntryRepository,
    private val categories: CategoryRepository,
) {
    /** The job can be started by the app opening and by the background job at once: one at a time. */
    private val running = Mutex()

    fun observe(): Flow<List<RecurringRule>> = dao.observeAll().map { rows -> rows.map { it.toRule() } }

    suspend fun get(id: String): RecurringRule? = dao.get(id)?.takeIf { !it.isDeleted }?.toRule()

    /**
     * Saves a rule (new when [RecurringRule.id] is empty). Its next date is the first date on or after
     * today, or after [madeFromEntryOn] when it was made from an entry already saved that day.
     */
    suspend fun save(
        rule: RecurringRule,
        madeFromEntryOn: LocalDate? = null,
        today: LocalDate = LocalDate.now(),
        now: Long = System.currentTimeMillis(),
    ): Result<String> {
        (Recurring.nameError(rule.name) ?: Recurring.scheduleError(rule))?.let { return Result.failure(IllegalArgumentException(it)) }
        val old = rule.id.takeIf { it.isNotEmpty() }?.let { dao.get(it) }
        val start = LocalDate.parse(rule.startDate)
        val next = when {
            madeFromEntryOn != null -> Recurring.nextAfterExisting(rule, madeFromEntryOn)
            // A new rule starting in the past catches up from its start date, like a phone that was off.
            old == null -> Recurring.firstDate(rule)
            // An edited rule starts again from today, so changing it never re-adds past entries.
            else -> Recurring.nextAfterExisting(rule.copy(startDate = maxOf(start, today).toString()), today.minusDays(1))
        }
        val id = old?.id ?: UUID.randomUUID().toString()
        dao.upsert(
            RecurringRuleEntity(
                id = id, createdAt = old?.createdAt ?: now, updatedAt = now, name = rule.name.trim(),
                entry = DraftCodec.encode(rule.draft), frequency = rule.frequency.name, interval = rule.interval,
                dayOfMonth = rule.dayOfMonth.takeIf { rule.frequency == Frequency.MONTHLY || rule.frequency == Frequency.YEARLY },
                dayOfWeek = Recurring.encodeDays(rule.weekDays).takeIf { rule.frequency == Frequency.WEEKLY },
                startDate = rule.startDate, endDate = rule.endDate, nextDate = next.toString(), mode = rule.mode.name,
                isPaused = rule.isPaused,
            ),
        )
        return Result.success(id)
    }

    /** Pausing stops a rule. Resuming starts again from today: the paused days are not filled in. */
    suspend fun setPaused(id: String, paused: Boolean, today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()) {
        val r = dao.get(id) ?: return
        val next = if (paused) r.nextDate else {
            val rule = r.toRule()
            var d = LocalDate.parse(r.nextDate)
            while (d.isBefore(today)) d = Recurring.following(rule, d)
            d.toString()
        }
        dao.upsert(r.copy(isPaused = paused, nextDate = next, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /** Deleting a rule never deletes the entries it made. */
    suspend fun delete(id: String, now: Long = System.currentTimeMillis()) {
        val r = dao.get(id) ?: return
        dao.upsert(r.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = SyncStatus.PENDING))
    }

    /**
     * Paid on Coming up for a "Remind me" rule (spec 14.3): once the entry is saved, the rule moves past [due], so the
     * row leaves Coming up and no reminder comes for it. A rule already past [due] is left as it is.
     */
    suspend fun markPaid(ruleId: String, due: LocalDate, now: Long = System.currentTimeMillis()) {
        running.withLock {
            val row = dao.get(ruleId) ?: return
            if (LocalDate.parse(row.nextDate) > due) return
            dao.setNextDate(ruleId, Recurring.following(row.toRule(), due).toString(), now)
        }
    }

    /** The form a rule fills for [date]: archived accounts and categories are left empty. */
    suspend fun formFor(rule: RecurringRule, date: String): EntryForm {
        val liveAccounts = entries.observeAccounts().first().map { it.id }.toSet()
        val liveCategories = categories.observe().first().filter { !it.isArchived }.map { it.id }.toSet()
        return Templates.fill(rule.draft, date, null, liveAccounts, liveCategories)
    }

    /**
     * The daily job (spec 2.7): makes every entry due up to [today], catching up on missed days.
     * Each date is made once: a date the rule already has an entry for is skipped, and the rule
     * moves on after every entry, so running twice, or stopping halfway, never makes a second one.
     * Returns what needs a notification.
     */
    suspend fun runDue(today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()): List<DueReminder> = running.withLock {
        val reminders = mutableListOf<DueReminder>()
        for (row in dao.due(today.toString())) {
            val rule = row.toRule()
            val (dates, _) = Recurring.due(rule, today)
            for (date in dates) {
                val day = date.toString()
                if (dao.entriesOn(rule.id, day) == 0) {
                    when (rule.mode) {
                        RecurringMode.REMIND -> reminders += DueReminder(rule.id, rule.name, day, couldNotAdd = false)
                        RecurringMode.AUTO -> entries.save(null, formFor(rule, day), now, recurringRuleId = rule.id)
                            .onFailure { reminders += DueReminder(rule.id, rule.name, day, couldNotAdd = true) }
                    }
                }
                dao.setNextDate(rule.id, Recurring.following(rule, date).toString(), now)
            }
        }
        reminders
    }

    private fun RecurringRuleEntity.toRule() = RecurringRule(
        id = id, name = name, draft = DraftCodec.decode(entry), frequency = Frequency.from(frequency), interval = interval,
        weekDays = Recurring.decodeDays(dayOfWeek), dayOfMonth = dayOfMonth, startDate = startDate, endDate = endDate,
        nextDate = nextDate, mode = RecurringMode.from(mode), isPaused = isPaused,
    )
}
