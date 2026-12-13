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
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.Budgets

/** The Budgets card on Home (spec 11.2): a bar for each budget this month. Tapping opens the Plan tab. */
@Composable
fun BudgetsHomeCard(viewModel: PlanViewModel, onlyAlerting: Boolean, showAmounts: Boolean = true, onOpen: () -> Unit) {
    val view by viewModel.budgetMonth.collectAsStateWithLifecycle()
    val month = view ?: return
    val list = Budgets.forHome(month.statuses, onlyAlerting)
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionHeading("Budgets", Modifier.weight(1f))
        TextButton(onClick = onOpen) { Text("See all") }
    }
    AppCard(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (list.isEmpty()) {
                Text(
                    if (month.statuses.isEmpty()) "No budgets yet. Add one on the Plan tab." else "No budget has reached an alert point this month.",
                    style = MaterialTheme.typography.bodyMedium, color = grey,
                )
            }
            list.forEach { s ->
                val name = month.categories.firstOrNull { it.id == s.categoryId }?.name ?: BudgetRepository.ALL_NAME
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (showAmounts) Money.formatList(s.spentPaise) + " of " + Money.formatList(s.limitPaise) else s.percent.toString() + "%",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    BudgetBar(s, viewModel.today(), Modifier.padding(top = 6.dp))
                    if (showAmounts) PaceText(s, viewModel.today())
                }
            }
        }
    }
}

/** The Goals card on Home (spec 11.2): each active goal with its progress bar. Tapping opens the Plan tab. */
@Composable
fun GoalsHomeCard(viewModel: PlanViewModel, showAmounts: Boolean = true, onOpen: () -> Unit) {
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val active = goals.filter { it.isActive }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionHeading("Goals", Modifier.weight(1f))
        TextButton(onClick = onOpen) { Text("See all") }
    }
    AppCard(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (active.isEmpty()) {
                Text("No goals yet. Add one on the Plan tab.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            active.forEach { g ->
                Column {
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
