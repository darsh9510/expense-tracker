package com.darsh.expensetracker.feature.planning.ui

import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.designsystem.BottomBarSpace
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.database.dao.ReportCategoryRow
import com.darsh.expensetracker.feature.planning.data.BudgetMonth
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.BudgetStatus
import com.darsh.expensetracker.feature.planning.domain.Budgets
import java.time.format.DateTimeFormatter

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")

/** The Plan tab: budgets (spec 6.1), goals (spec 6.2), 80C (spec 6.8) and the next 30 days (spec 6.4). */
@Composable
fun PlanScreen(viewModel: PlanViewModel, onOpenBudget: (String?) -> Unit, onAddGoal: () -> Unit, onOpenGoal: (String) -> Unit, onOpenRoute: (String) -> Unit) {
    val view by viewModel.budgetMonth.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val money by viewModel.money.collectAsStateWithLifecycle()
    val upcoming by viewModel.upcoming.collectAsStateWithLifecycle()
    val accountNames by viewModel.accountNames.collectAsStateWithLifecycle()
    val tax by viewModel.tax.collectAsStateWithLifecycle()
    var showFinished by remember { mutableStateOf(false) }
    val month = view ?: return

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.md, top = LocalTopBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionHeading("Budgets", Modifier.weight(1f))
                Text(month.month.format(MONTH), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val sorted = month.statuses.sortedWith(compareBy<BudgetStatus> { it.categoryId != null }.thenByDescending { it.percent })
        if (sorted.isEmpty()) {
            item {
                Text(
                    "Set a monthly limit for a category and see how much is left. You'll get a notification at 80% and at 100%.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(sorted, key = { it.categoryId ?: BudgetRepository.ALL }) { s ->
            BudgetCard(s, month.categories.firstOrNull { it.id == s.categoryId }, viewModel, onClick = { onOpenBudget(s.categoryId) })
        }
        item {
            val hasOverall = month.statuses.any { it.categoryId == null }
            val free = viewModel.freeCategories(month)
            if (!hasOverall || free.isNotEmpty()) {
                OutlinedButton(onClick = { viewModel.startNew(if (hasOverall) free.first().id else null) }) {
                    AppIconView(AppIcon.Add, null, size = 18.dp)
                    Text("Add budget", Modifier.padding(start = Spacing.sm))
                }
            }
        }

        // ----- Goals (spec 6.2) -----
        item { SectionHeading("Goals", Modifier.padding(top = Spacing.md)) }
        val active = goals.filter { it.isActive }
        val finished = goals.filter { !it.isActive }
        if (goals.isEmpty()) {
            item {
                Text(
                    "Saving for something? Add a goal with a target and a date, and note money as you set it aside.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(active, key = { "goal:" + it.id }) { g -> GoalCard(g, viewModel, onOpen = { onOpenGoal(g.id) }) }
        item {
            OutlinedButton(onClick = onAddGoal) {
                AppIconView(AppIcon.Add, null, size = 18.dp)
                Text("Add goal", Modifier.padding(start = Spacing.sm))
            }
        }
        if (finished.isNotEmpty()) {
            item {
                TextButton(onClick = { showFinished = !showFinished }) {
                    Text((if (showFinished) "Hide finished" else "Show finished") + " (" + finished.size + ")")
                }
            }
            if (showFinished) items(finished, key = { "goal:" + it.id }) { g -> GoalCard(g, viewModel, onOpen = { onOpenGoal(g.id) }) }
        }
        // ----- 80C (spec 6.8) -----
        tax?.let { items -> item { TaxCard(items, viewModel.today()) } }

        // ----- Next 30 days (spec 6.4) -----
        upcoming?.let { list ->
            item { Spacer(Modifier.size(Spacing.sm)) }
            item { UpcomingSection(list, accountNames, viewModel.today(), onOpenRoute) }
        }
        item { BottomBarSpace() }
    }

    form?.let { BudgetDialog(it, month, viewModel) }
    money?.let { m -> MoneyDialog(m, goals.firstOrNull { it.id == m.goalId }, viewModel) }
}

@Composable
private fun BudgetCard(s: BudgetStatus, category: ReportCategoryRow?, viewModel: PlanViewModel, onClick: () -> Unit) {
    val name = category?.name ?: BudgetRepository.ALL_NAME
    val color = levelColor(s.level)
    AppCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(
                    category?.let { iconByName(it.icon) } ?: AppIcon.Plan, null,
                    tint = category?.let { hexColor(it.color) } ?: MaterialTheme.colorScheme.primary,
                )
                Text(name, Modifier.weight(1f).padding(start = Spacing.sm), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                TextButton(onClick = { viewModel.startEdit(s.categoryId, s.limitPaise) }) { Text("Edit") }
            }
            Text(
                Money.formatList(s.spentPaise) + " of " + Money.formatList(s.limitPaise) + " · " + s.percent + "%",
                style = MaterialTheme.typography.bodyLarge,
            )
            ProgressBar(s.fraction, color)
            Text(
                Budgets.perDayText(s, viewModel.today()),
                style = MaterialTheme.typography.bodySmall,
                color = if (s.leftPaise < 0) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetDialog(form: BudgetForm, month: BudgetMonth, viewModel: PlanViewModel) {
    val hasOverall = month.statuses.any { it.categoryId == null }
    val choices: List<Pair<String?, String>> = buildList {
        if (!hasOverall || (!form.isNew && form.categoryId == null)) add(null to BudgetRepository.ALL_NAME)
        viewModel.freeCategories(month).forEach { add(it.id to it.name) }
    }
    val currentName = if (form.categoryId == null) BudgetRepository.ALL_NAME else month.categories.firstOrNull { it.id == form.categoryId }?.name.orEmpty()
    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text(if (form.isNew) "Add budget" else "$currentName budget") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (form.isNew) {
                    Text("Category", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        choices.forEach { (id, label) ->
                            FilterChip(selected = form.categoryId == id, onClick = { viewModel.pickCategory(id) }, label = { Text(label) })
                        }
                    }
                }
                AmountField(form.amountText, viewModel::setAmount, "Monthly limit")
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (!form.isNew) {
                    Text("A new limit applies from this month. Earlier months keep theirs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = { TextButton(onClick = viewModel::save) { Text("Save") } },
        dismissButton = {
            Row {
                if (!form.isNew) TextButton(onClick = viewModel::delete) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = viewModel::dismiss) { Text("Cancel") }
            }
        },
    )
}
