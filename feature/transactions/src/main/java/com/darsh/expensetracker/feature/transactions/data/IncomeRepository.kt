package com.darsh.expensetracker.feature.transactions.data

import com.darsh.expensetracker.core.common.PlannedReminder
import com.darsh.expensetracker.core.common.ReminderSource
import com.darsh.expensetracker.core.database.SettingsStore
import com.darsh.expensetracker.core.database.dao.IncomeSourceDao
import com.darsh.expensetracker.core.database.entity.IncomeSourceEntity
import com.darsh.expensetracker.core.database.entity.SyncStatus
import com.darsh.expensetracker.feature.transactions.domain.EntryDraft
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.Frequency
import com.darsh.expensetracker.feature.transactions.domain.Income
import com.darsh.expensetracker.feature.transactions.domain.IncomeEntry
import com.darsh.expensetracker.feature.transactions.domain.RecurringMode
import com.darsh.expensetracker.feature.transactions.domain.RecurringRule
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Salary and allowance (specs 4.7 and 4.8). The salary itself is a recurring rule from v0.2. */
@Singleton
class IncomeRepository @Inject constructor(
    private val dao: IncomeSourceDao,
    private val recurring: RecurringRepository,
    private val settings: SettingsStore,
) {
    fun observeSources(): Flow<List<IncomeSourceEntity>> = dao.observeAll()

    fun observeEntries(): Flow<List<IncomeEntry>> =
        dao.observeEntries(listOf(Income.SALARY_CATEGORY, Income.ALLOWANCE_CATEGORY))
            .map { rows -> rows.map { IncomeEntry(it.date, it.amountPaise, it.categoryId) } }

    /** Your recurring income rules that aren't your salary: made by hand in v0.2, and can become it. */
    fun observeOtherRules(): Flow<List<RecurringRule>> = recurring.observe().map { rules -> rules.filter { it.draft.type == EntryType.INCOME } }

    suspend fun salary(): IncomeSourceEntity? = dao.all().firstOrNull { it.kind == FIXED && it.categoryId == Income.SALARY_CATEGORY }

    suspend fun allowance(): IncomeSourceEntity? = dao.all().firstOrNull { it.kind == VARIABLE && it.categoryId == Income.ALLOWANCE_CATEGORY }

    suspend fun rule(id: String): RecurringRule? = recurring.get(id)

    /** The allowance line is there from the start (spec 4.8). */
    suspend fun ensureAllowance(now: Long = System.currentTimeMillis()) {
        if (allowance() != null) return
        dao.upsert(
            IncomeSourceEntity(
                id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, name = "Allowance from dad", kind = VARIABLE,
                expectedAmountPaise = null, accountId = null, categoryId = Income.ALLOWANCE_CATEGORY, recurringRuleId = null,
            ),
        )
    }

    /**
     * Sets up the salary, or changes it from [Income.SalaryCheck.Valid.start] (spec 4.7). A change ends the old rule
     * the day before, so salary already added keeps its amount. Returns an error message, or null.
     */
    suspend fun saveSalary(v: Income.SalaryCheck.Valid, today: LocalDate = LocalDate.now(), now: Long = System.currentTimeMillis()): String? {
        val source = salary()
        val old = source?.recurringRuleId?.let { recurring.get(it) }
        val rule = RecurringRule(
            id = "", name = v.name,
            draft = EntryDraft(EntryType.INCOME, v.amountPaise, Income.SALARY_CATEGORY, null, v.accountId, null, v.name, emptyList()),
            frequency = Frequency.MONTHLY, interval = 1, weekDays = emptySet(), dayOfMonth = v.payday,
            startDate = v.start.toString(), endDate = null, nextDate = v.start.toString(), mode = RecurringMode.AUTO, isPaused = false,
        )
        val ruleId = if (old != null && LocalDate.parse(old.startDate) >= v.start) {
            // It hasn't started yet: change the rule itself.
            recurring.save(rule.copy(id = old.id), today = today).getOrElse { return it.message }
        } else {
            if (old != null) recurring.save(old.copy(endDate = Income.oldRuleEnds(v.start).toString()), today = today).getOrElse { return it.message }
            recurring.save(rule, today = today).getOrElse { return it.message }
        }
        dao.upsert(
            source?.copy(
                name = v.name, expectedAmountPaise = v.amountPaise, accountId = v.accountId, recurringRuleId = ruleId,
                updatedAt = now, syncStatus = SyncStatus.PENDING,
            ) ?: IncomeSourceEntity(
                id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, name = v.name, kind = FIXED,
                expectedAmountPaise = v.amountPaise, accountId = v.accountId, categoryId = Income.SALARY_CATEGORY, recurringRuleId = ruleId,
            ),
        )
        return null
    }

    /** Stops the salary after [lastDay] (a job change). The line stays for history. */
    suspend fun stopSalary(lastDay: LocalDate, today: LocalDate = LocalDate.now()) {
        val r = salary()?.recurringRuleId?.let { recurring.get(it) } ?: return
        recurring.save(r.copy(endDate = maxOf(lastDay, LocalDate.parse(r.startDate)).toString()), today = today)
    }

    /** Makes a rule you made by hand in v0.2 your salary. */
    suspend fun makeSalary(ruleId: String, now: Long = System.currentTimeMillis()) {
        val r = recurring.get(ruleId) ?: return
        val existing = salary()
        dao.upsert(
            existing?.copy(recurringRuleId = r.id, name = r.name, expectedAmountPaise = r.draft.amountPaise, accountId = r.draft.accountId, updatedAt = now, syncStatus = SyncStatus.PENDING)
                ?: IncomeSourceEntity(
                    id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, name = r.name, kind = FIXED,
                    expectedAmountPaise = r.draft.amountPaise, accountId = r.draft.accountId, categoryId = Income.SALARY_CATEGORY, recurringRuleId = r.id,
                ),
        )
    }

    suspend fun allowanceReminderDay(): Int? = settings.getString(SettingsStore.Key.AllowanceReminderDay).toIntOrNull()

    suspend fun setAllowanceReminderDay(day: Int?) = settings.set(SettingsStore.Key.AllowanceReminderDay, day?.toString().orEmpty())

    suspend fun allowanceLoggedIn(month: YearMonth): Boolean = dao.countInMonth(Income.ALLOWANCE_CATEGORY, month.toString()) > 0

    companion object {
        const val FIXED = "FIXED"
        const val VARIABLE = "VARIABLE"
    }
}

/** The monthly "log your allowance" reminder (spec 4.8). */
class AllowanceReminderSource @Inject constructor(private val income: IncomeRepository) : ReminderSource {
    override suspend fun planned(now: Long, zone: ZoneId): List<PlannedReminder> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return listOfNotNull(Income.allowanceReminder(income.allowanceReminderDay(), income.allowanceLoggedIn(YearMonth.from(today)), today, zone))
    }
}

@Module
@InstallIn(SingletonComponent::class)
interface IncomeReminderModule {
    @Binds @IntoSet fun allowance(source: AllowanceReminderSource): ReminderSource
}
