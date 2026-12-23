package com.darsh.expensetracker.feature.planning.data

import androidx.room.withTransaction
import com.darsh.expensetracker.core.database.AppDatabase
import com.darsh.expensetracker.core.database.entity.GoalContributionEntity
import com.darsh.expensetracker.core.database.entity.SavingsGoalEntity
import com.darsh.expensetracker.feature.planning.domain.Goal
import com.darsh.expensetracker.feature.planning.domain.Goals
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** What a goal form saves. */
data class GoalInput(
    val name: String,
    val targetPaise: Long,
    val targetDate: LocalDate?,
    val monthlyPlanPaise: Long?,
    val icon: String,
    val color: String,
)

/**
 * Savings goals (spec 6.2). Money set aside is a note of intent: it never moves money between accounts,
 * so balances are untouched.
 */
@Singleton
class GoalRepository @Inject constructor(private val db: AppDatabase) {
    private val dao get() = db.planningDao()

    /** Every goal with its saved total, and what was added in [month]. */
    fun observeGoals(month: YearMonth): Flow<List<Goal>> =
        combine(dao.observeGoals(), dao.observeGoalTotals(com.darsh.expensetracker.core.common.PayMonth.start(month).toString(), com.darsh.expensetracker.core.common.PayMonth.end(month).toString())) { goals, totals ->
            val byId = totals.associateBy { it.goalId }
            goals.map { g ->
                Goal(
                    g.id, g.name, g.targetPaise, g.targetDate?.let(LocalDate::parse), g.monthlyPlanPaise, g.icon, g.color, g.status,
                    savedPaise = byId[g.id]?.savedPaise ?: 0, addedThisMonthPaise = byId[g.id]?.addedInMonthPaise ?: 0,
                )
            }
        }

    fun observeContributions(goalId: String): Flow<List<GoalContributionEntity>> = dao.observeContributions(goalId)

    suspend fun get(id: String): SavingsGoalEntity? = dao.goal(id)

    suspend fun save(id: String?, input: GoalInput, now: Long = System.currentTimeMillis()): String = db.withTransaction {
        val old = id?.let { dao.goal(it) }
        val saved = old?.let { dao.goalSaved(it.id) } ?: 0
        // A goal whose target was raised above what's saved is active again; one lowered to what's saved is done.
        val status = when {
            old == null -> Goals.ACTIVE
            old.status == Goals.CANCELLED -> Goals.CANCELLED
            saved >= input.targetPaise -> Goals.DONE
            else -> Goals.ACTIVE
        }
        val row = SavingsGoalEntity(
            id = old?.id ?: UUID.randomUUID().toString(),
            createdAt = old?.createdAt ?: now,
            updatedAt = now,
            name = input.name.trim(),
            targetPaise = input.targetPaise,
            targetDate = input.targetDate?.toString(),
            monthlyPlanPaise = input.monthlyPlanPaise,
            icon = input.icon,
            color = input.color,
            status = status,
        )
        dao.upsertGoal(row)
        row.id
    }

    /**
     * Adds money ([amountPaise] above 0) or takes it back (below 0). Taking back more than is saved is refused
     * (returns false). Reaching the target marks the goal Done.
     */
    suspend fun contribute(goalId: String, amountPaise: Long, date: LocalDate, note: String?, now: Long = System.currentTimeMillis()): Boolean =
        db.withTransaction {
            val g = dao.goal(goalId) ?: return@withTransaction false
            val saved = dao.goalSaved(goalId)
            if (amountPaise == 0L || (amountPaise < 0 && !Goals.canTakeBack(-amountPaise, saved))) return@withTransaction false
            dao.upsertContribution(
                GoalContributionEntity(UUID.randomUUID().toString(), createdAt = now, updatedAt = now, goalId = goalId, amountPaise = amountPaise, date = date.toString(), note = note?.trim()?.ifEmpty { null }),
            )
            val newSaved = saved + amountPaise
            val status = when {
                g.status == Goals.ACTIVE && newSaved >= g.targetPaise -> Goals.DONE
                g.status == Goals.DONE && newSaved < g.targetPaise -> Goals.ACTIVE
                else -> g.status
            }
            if (status != g.status) dao.upsertGoal(g.copy(status = status, updatedAt = now, syncStatus = "PENDING"))
            true
        }

    suspend fun setStatus(goalId: String, status: String, now: Long = System.currentTimeMillis()) {
        val g = dao.goal(goalId) ?: return
        dao.upsertGoal(g.copy(status = status, updatedAt = now, syncStatus = "PENDING"))
    }

    /** Moves a goal to Trash. Its contributions stay with it. */
    suspend fun delete(goalId: String, now: Long = System.currentTimeMillis()) {
        val g = dao.goal(goalId) ?: return
        dao.upsertGoal(g.copy(isDeleted = true, deletedAt = now, updatedAt = now, syncStatus = "PENDING"))
    }
}
