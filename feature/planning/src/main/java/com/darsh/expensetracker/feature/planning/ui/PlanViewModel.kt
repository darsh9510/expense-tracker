package com.darsh.expensetracker.feature.planning.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.dao.ReportCategoryRow
import com.darsh.expensetracker.core.database.entity.GoalContributionEntity
import com.darsh.expensetracker.feature.planning.data.GoalInput
import com.darsh.expensetracker.feature.planning.data.GoalRepository
import com.darsh.expensetracker.feature.planning.data.UpcomingRepository
import com.darsh.expensetracker.feature.planning.data.TaxRepository
import com.darsh.expensetracker.feature.planning.domain.TaxItem
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.feature.planning.domain.Goal
import com.darsh.expensetracker.feature.planning.domain.Goals
import com.darsh.expensetracker.feature.planning.domain.Planner
import com.darsh.expensetracker.feature.planning.domain.SafeToSpend
import com.darsh.expensetracker.feature.planning.data.BudgetMonth
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.Budgets
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** The budget being added or changed. [categoryId] null with [isNew] false is the overall budget. */
data class BudgetForm(
    val isNew: Boolean,
    val categoryId: String?,
    val amountText: String,
    val error: String? = null,
    /** The category the budget had when opened, so a change of category moves it. */
    val startedAs: String? = categoryId,
    /** When it warns you (spec 10.6). Empty means no alerts. */
    val alertPoints: List<Int> = Budgets.DEFAULT_POINTS,
    /** Points typed in for this budget (spec 11.1). One turned off stays as a chip until you save. */
    val typedPoints: List<Int> = alertPoints - Budgets.CHOICES.toSet(),
    /** What's left this month is added to next month, and an overspend taken off (spec 14.2). */
    val carryOver: Boolean = false,
)

/** The goal being added or changed (spec 6.2). */
data class GoalForm(
    val id: String?,
    val name: String = "",
    val targetText: String = "",
    val targetDate: LocalDate? = null,
    val planText: String = "",
    val icon: String = GOAL_ICONS.first(),
    val color: String = GOAL_COLORS.first(),
    val error: String? = null,
)

/** Money being added to a goal or taken back. */
data class MoneyForm(val goalId: String, val adding: Boolean, val amountText: String = "", val note: String = "", val error: String? = null)

/** Icons and colours a goal can have. */
val GOAL_ICONS = listOf("Wallet", "Shopping", "Travel", "Home", "Education", "Gifts", "Health", "Transport", "Investment")
val GOAL_COLORS = listOf("#2196F3", "#4CAF50", "#FF9800", "#9C27B0", "#E91E63", "#009688", "#795548")

/** The Plan tab (v0.6): budgets (spec 6.1) and goals (spec 6.2). */
@OptIn(ExperimentalCoroutinesApi::class)
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlanViewModel @Inject constructor(
    private val budgets: BudgetRepository,
    private val goalRepo: GoalRepository,
    upcomingRepo: UpcomingRepository,
    taxRepo: TaxRepository,
    private val settings: com.darsh.expensetracker.core.database.SettingsStore,
    yearlyRepo: com.darsh.expensetracker.feature.planning.data.YearlyCostRepository,
) : ViewModel() {
    /** This month, which may start on payday (spec 18.1). */
    private val month: YearMonth get() = com.darsh.expensetracker.core.common.PayMonth.now()

    /** This financial year's 80C items (spec 6.8). */
    val tax: StateFlow<List<TaxItem>?> = taxRepo.observeYear(LocalDate.now()).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The next 30 days (spec 6.4). */
    val upcoming: StateFlow<List<Upcoming>?> = upcomingRepo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Safe to spend on Home (spec 6.3), worked out from the same upcoming list. */
    val safeToSpend: StateFlow<SafeToSpend?> = combine(
        budgets.observeSpendAccounts(), upcomingRepo.observe(), com.darsh.expensetracker.core.common.PayMonth.day.flatMapLatest { goalRepo.observeGoals(month) },
        yearlyRepo.observe(),
    ) { accounts, upcoming, goals, yearly ->
        val today = LocalDate.now()
        Planner.safeToSpend(today, accounts, upcoming, goals.sumOf { Goals.planLeftThisMonth(it) }, com.darsh.expensetracker.feature.planning.domain.YearlyCosts.putAsideThisMonth(yearly, today))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Yearly costs, spread over the year (spec 18.2). */
    val yearlyCosts: StateFlow<List<com.darsh.expensetracker.feature.planning.domain.YearlyCost>> =
        yearlyRepo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The accounts Safe to spend counts, the same on Home and Entries (spec 15.1). Empty = All accounts. */
    val safePicked: StateFlow<Set<String>> = settings.observeString(com.darsh.expensetracker.core.database.SettingsStore.Key.SafeToSpendAccounts)
        .map { com.darsh.expensetracker.feature.planning.domain.SafeChoice.decode(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Tick or untick one account; null goes back to All accounts. */
    fun pickSafeAccount(id: String?) {
        val s = safeToSpend.value
        val now = if (s == null) safePicked.value else com.darsh.expensetracker.feature.planning.domain.SafeChoice.inForce(s, safePicked.value)
        val next = if (id == null) emptySet() else com.darsh.expensetracker.feature.planning.domain.SafeChoice.toggle(now, id)
        viewModelScope.launch {
            settings.set(com.darsh.expensetracker.core.database.SettingsStore.Key.SafeToSpendAccounts,
                com.darsh.expensetracker.feature.planning.domain.SafeChoice.encode(next))
        }
    }

    /** Account names, for the upcoming list. */
    val accountNames: StateFlow<Map<String, String>> = budgets.observeAccountNames().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val budgetMonth: StateFlow<BudgetMonth?> =
        com.darsh.expensetracker.core.common.PayMonth.day.flatMapLatest { budgets.observeMonth(month) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Changes when this month's spending does, so the app can check budget alerts right after a save. */
    val spendingSignal: Flow<Long> = com.darsh.expensetracker.core.common.PayMonth.day.flatMapLatest { budgets.observeSpendingSignal(month) }

    private val _form = MutableStateFlow<BudgetForm?>(null)
    val form: StateFlow<BudgetForm?> = _form.asStateFlow()

    fun today(): LocalDate = LocalDate.now()

    // ----- Goals (spec 6.2) -----

    val goals: StateFlow<List<Goal>> = com.darsh.expensetracker.core.common.PayMonth.day.flatMapLatest { goalRepo.observeGoals(month) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _goalForm = MutableStateFlow<GoalForm?>(null)
    val goalForm: StateFlow<GoalForm?> = _goalForm.asStateFlow()

    val contributions: StateFlow<List<GoalContributionEntity>> = _goalForm
        .flatMapLatest { f -> f?.id?.let(goalRepo::observeContributions) ?: flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _money = MutableStateFlow<MoneyForm?>(null)
    val money: StateFlow<MoneyForm?> = _money.asStateFlow()

    fun startNewGoal() { _goalForm.value = GoalForm(id = null) }

    fun startEditGoal(id: String) {
        viewModelScope.launch {
            val g = goalRepo.get(id) ?: return@launch
            _goalForm.value = GoalForm(
                id = g.id, name = g.name, targetText = amountText(g.targetPaise), targetDate = g.targetDate?.let(LocalDate::parse),
                planText = g.monthlyPlanPaise?.let { amountText(it) }.orEmpty(), icon = g.icon, color = g.color,
            )
        }
    }

    fun editGoal(change: (GoalForm) -> GoalForm) { _goalForm.value = _goalForm.value?.let(change)?.copy(error = null) }

    /** The plan that reaches the target by the date, for the "Use" button. */
    fun suggestion(f: GoalForm): Long? {
        val target = Money.parse(f.targetText) ?: return null
        val saved = f.id?.let { id -> goals.value.firstOrNull { it.id == id }?.savedPaise } ?: 0
        return Goals.suggestedPlan(target, saved, f.targetDate, today())
    }

    /** How long the goal takes at the plan being typed (spec 6.2). */
    fun timeToReach(f: GoalForm): String? {
        val target = Money.parse(f.targetText)?.takeIf { it > 0 } ?: return null
        val existing = f.id?.let { id -> goals.value.firstOrNull { it.id == id } }
        val plan = if (f.planText.isBlank()) null else Money.parse(f.planText)
        val goal = Goal(
            id = f.id ?: "", name = f.name, targetPaise = target, targetDate = f.targetDate, monthlyPlanPaise = plan,
            icon = f.icon, color = f.color, status = Goals.ACTIVE,
            savedPaise = existing?.savedPaise ?: 0, addedThisMonthPaise = existing?.addedThisMonthPaise ?: 0,
        )
        return Goals.timeToReachText(goal, today())
    }

    fun saveGoal(onDone: () -> Unit) {
        val f = _goalForm.value ?: return
        val target = Money.parse(f.targetText)?.takeIf { it > 0 }
        val plan = if (f.planText.isBlank()) null else Money.parse(f.planText)
        val error = when {
            f.name.isBlank() -> "Give the goal a name"
            target == null -> "Enter a target above ₹0"
            f.planText.isNotBlank() && plan == null -> "Enter a monthly amount, or leave it empty"
            else -> null
        }
        if (error != null) { _goalForm.value = f.copy(error = error); return }
        viewModelScope.launch {
            goalRepo.save(f.id, GoalInput(f.name, target!!, f.targetDate, plan?.takeIf { it > 0 }, f.icon, f.color))
            _goalForm.value = null
            onDone()
        }
    }

    fun setGoalStatus(status: String, onDone: () -> Unit) {
        val id = _goalForm.value?.id ?: return
        viewModelScope.launch { goalRepo.setStatus(id, status); _goalForm.value = null; onDone() }
    }

    fun deleteGoal(onDone: () -> Unit) {
        val id = _goalForm.value?.id ?: return
        viewModelScope.launch { goalRepo.delete(id); _goalForm.value = null; onDone() }
    }

    fun startMoney(goalId: String, adding: Boolean) { _money.value = MoneyForm(goalId, adding) }
    fun editMoney(change: (MoneyForm) -> MoneyForm) { _money.value = _money.value?.let(change)?.copy(error = null) }
    fun dismissMoney() { _money.value = null }

    fun saveMoney() {
        val m = _money.value ?: return
        val amount = Money.parse(m.amountText)?.takeIf { it > 0 }
        if (amount == null) { _money.value = m.copy(error = "Enter an amount above ₹0"); return }
        viewModelScope.launch {
            val ok = goalRepo.contribute(m.goalId, if (m.adding) amount else -amount, today(), m.note)
            _money.value = if (ok) null else m.copy(error = "You can't take back more than is saved")
        }
    }

    private fun amountText(paise: Long): String =
        (paise / 100).toString() + if (paise % 100 != 0L) "." + (paise % 100).toString().padStart(2, '0') else ""

    /** Top-level spending categories that don't have a budget yet. */
    fun freeCategories(view: BudgetMonth): List<ReportCategoryRow> {
        val used = view.statuses.map { it.categoryId }.toSet()
        return view.categories.filter { it.kind == "EXPENSE" && it.parentId == null && !it.isDeleted && it.id !in used }
            .sortedBy { it.name }
    }

    fun startNew(categoryId: String?) { _form.value = BudgetForm(isNew = true, categoryId = categoryId, amountText = "") }

    /** Opens a budget to change. [plainPaise] is its own amount, without any carry (spec 14.2). */
    fun startEdit(categoryId: String?, plainPaise: Long, alertPoints: List<Int> = Budgets.DEFAULT_POINTS, carryOver: Boolean = false) {
        _form.value = BudgetForm(isNew = false, categoryId = categoryId, amountText = amountText(plainPaise), alertPoints = alertPoints, carryOver = carryOver)
    }

    /** The Carry over switch (spec 14.2). */
    fun setCarryOver(on: Boolean) { _form.value = _form.value?.copy(carryOver = on) }

    /** Turns one alert point on or off (spec 10.6). */
    fun togglePoint(point: Int) {
        _form.value = _form.value?.let { f ->
            f.copy(alertPoints = if (point in f.alertPoints) f.alertPoints - point else Budgets.withPoint(f.alertPoints, point))
        }
    }

    /** Adds a point you typed (spec 11.1), turned on. Returns false if [text] isn't a whole number from 1 to 500. */
    fun addOwnPoint(text: String): Boolean {
        val point = Budgets.parseOwnPoint(text) ?: return false
        _form.value = _form.value?.let { f ->
            val on = Budgets.withPoint(f.alertPoints, point)
            f.copy(alertPoints = on, typedPoints = if (point in on && point !in Budgets.CHOICES) (f.typedPoints + point).distinct().sorted() else f.typedPoints)
        }
        return true
    }

    /** "No alerts" on clears every point; off brings back 80% and 100%. */
    fun setNoAlerts(off: Boolean) {
        _form.value = _form.value?.copy(alertPoints = if (off) emptyList() else Budgets.DEFAULT_POINTS)
    }

    fun pickCategory(categoryId: String?) { _form.value = _form.value?.copy(categoryId = categoryId, error = null) }
    fun setAmount(text: String) { _form.value = _form.value?.copy(amountText = text, error = null) }
    fun dismiss() { _form.value = null }

    fun save() {
        val f = _form.value ?: return
        val paise = Budgets.parseLimit(f.amountText)
        if (paise == null) { _form.value = f.copy(error = "Enter a monthly limit above ₹0"); return }
        viewModelScope.launch {
            if (!f.isNew && f.categoryId != f.startedAs) budgets.move(f.startedAs, f.categoryId, paise, month, alertPoints = f.alertPoints, carryOver = f.carryOver)
            else budgets.save(f.categoryId, paise, month, alertPoints = f.alertPoints, carryOver = f.carryOver)
            _form.value = null
        }
    }

    fun delete() {
        val f = _form.value ?: return
        viewModelScope.launch {
            budgets.delete(f.startedAs)
            _form.value = null
        }
    }
}
