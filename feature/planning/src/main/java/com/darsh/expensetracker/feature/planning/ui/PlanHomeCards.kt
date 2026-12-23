package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.HomeSheet
import com.darsh.expensetracker.core.designsystem.SummaryCard
import com.darsh.expensetracker.core.common.HomeLines
import com.darsh.expensetracker.feature.planning.domain.BudgetLevel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.Budgets

/**
 * The Budgets card on Home (spec 11.2), calm since spec 17.1: how much of this month's budgets is used and a line
 * such as "1 over, 4 on track"; tap for a sheet with a bar for each budget. Tapping a budget opens the Plan tab.
 */
@Composable
fun BudgetsHomeCard(viewModel: PlanViewModel, onlyAlerting: Boolean, showAmounts: Boolean = true, onOpen: () -> Unit, canOpen: () -> Boolean = { true }) {
    val view by viewModel.budgetMonth.collectAsStateWithLifecycle()
    val month = view ?: run { com.darsh.expensetracker.core.designsystem.LoadingCard(96.dp); return }
    var open by remember { mutableStateOf(false) }
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    if (month.statuses.isEmpty()) {
        SectionHeading("Budgets")
        TextButton(onClick = onOpen, modifier = Modifier.testTag("home-budgets-add")) { Text("Add a budget on the Plan tab") }
        return
    }
    // The budget for all spending, when there is one, already covers the rest; otherwise add the budgets up.
    val all = month.statuses.firstOrNull { it.categoryId == null }
    val spent = all?.spentPaise ?: month.statuses.sumOf { it.spentPaise }
    val limit = all?.limitPaise ?: month.statuses.sumOf { it.limitPaise }
    SummaryCard(
        title = "Budgets",
        main = Money.formatList(spent) + " of " + Money.formatList(limit),
        line = HomeLines.budgets(
            over = month.statuses.count { it.level == BudgetLevel.OVER },
            close = month.statuses.count { it.level == BudgetLevel.WARNING },
            onTrack = month.statuses.count { it.level == BudgetLevel.OK },
        ),
        tag = "home-budgets",
        onOpen = { if (canOpen()) open = true },
    )
    if (open) HomeSheet(title = "Budgets", tag = "budgets-sheet", onClose = { open = false }, seeAll = "All on Plan", onSeeAll = onOpen,
        subtitle = "This month") {
        val list = Budgets.forHome(month.statuses, onlyAlerting)
        if (list.isEmpty()) {
            Text("No budget has reached an alert point this month.", style = MaterialTheme.typography.bodyMedium, color = grey)
        }
        list.forEach { s ->
            val name = month.categories.firstOrNull { it.id == s.categoryId }?.name ?: BudgetRepository.ALL_NAME
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Open $name") { open = false; onOpen() }.padding(vertical = Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (showAmounts) Money.formatList(s.spentPaise) + " of " + Money.formatList(s.limitPaise) else s.percent.toString() + "%",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                BudgetBar(s, viewModel.today(), Modifier.padding(top = 6.dp))
                // "over" or "left" as well as the bar's colour (spec 17.3).
                Text(
                    com.darsh.expensetracker.core.common.Arrows.budgetWord(s.leftPaise),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (s.leftPaise < 0) levelColor(s.level) else grey,
                )
                if (showAmounts) PaceText(s, viewModel.today())
                if (showAmounts && s.categoryId == null) Budgets.overallShare(month.statuses)?.let { OverallShareLine(it) }
            }
        }
    }
}

/**
 * The Goals card on Home (spec 11.2), calm since spec 17.1: saved towards your goals and a count; tap for a sheet
 * with each active goal's bar. Tapping a goal opens the Plan tab.
 */
@Composable
fun GoalsHomeCard(viewModel: PlanViewModel, showAmounts: Boolean = true, onOpen: () -> Unit, canOpen: () -> Boolean = { true }) {
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val active = goals.filter { it.isActive }
    var open by remember { mutableStateOf(false) }
    if (active.isEmpty()) {
        SectionHeading("Goals")
        TextButton(onClick = onOpen, modifier = Modifier.testTag("home-goals-add")) { Text("Add a goal on the Plan tab") }
        return
    }
    SummaryCard(
        title = "Goals",
        main = Money.formatList(active.sumOf { it.savedPaise }) + " saved",
        line = HomeLines.goals(active.sumOf { it.targetPaise }, active.size),
        tag = "home-goals",
        onOpen = { if (canOpen()) open = true },
    )
    if (open) HomeSheet(title = "Goals", tag = "goals-sheet", onClose = { open = false }, seeAll = "All on Plan", onSeeAll = onOpen) {
        active.forEach { g ->
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Open ${g.name}") { open = false; onOpen() }.padding(vertical = Spacing.xs)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(g.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        (if (showAmounts) Money.formatList(g.savedPaise) + " of " + Money.formatList(g.targetPaise) + " · " else "") + g.percent + "%",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                ProgressBar(g.fraction, hexColor(g.color), Modifier.padding(top = 6.dp))
            }
        }
    }
}

/**
 * A category's budget on its category page (spec 13.3): the progress line and what's left, tapping through to the
 * budget page. Without a budget, a quiet "Set a budget" link.
 */
@Composable
fun CategoryBudget(viewModel: PlanViewModel, categoryId: String, onOpen: () -> Unit, onSet: () -> Unit) {
    val month by viewModel.budgetMonth.collectAsStateWithLifecycle()
    val m = month ?: return
    val s = m.statuses.firstOrNull { it.categoryId == categoryId }
    if (s == null) {
        androidx.compose.material3.TextButton(onClick = onSet, modifier = Modifier.testTag("category-set-budget")) { Text("Set a budget") }
        return
    }
    val color = levelColor(s.level)
    AppCard(Modifier.fillMaxWidth().clickable(onClickLabel = "Open the budget", onClick = onOpen).testTag("category-budget")) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("Budget", style = MaterialTheme.typography.titleSmall)
            Text(Money.formatList(s.spentPaise) + " of " + Money.formatList(s.limitPaise) + " · " + s.percent + "%", style = MaterialTheme.typography.bodyLarge)
            BudgetBar(s, viewModel.today())
            PaceText(s, viewModel.today())
            CarryText(s)
            Text(
                if (s.leftPaise >= 0) Money.formatList(s.leftPaise) + " left" else "Over by " + Money.formatList(-s.leftPaise),
                style = MaterialTheme.typography.bodySmall,
                color = if (s.leftPaise < 0) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
