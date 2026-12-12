package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.domain.Goal
import com.darsh.expensetracker.feature.planning.domain.Goals
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

/** One goal on the Plan tab: progress, how it's going, and buttons to add or take back money (spec 6.2). */
@Composable
internal fun GoalCard(goal: Goal, viewModel: PlanViewModel, onOpen: () -> Unit) {
    val tint = hexColor(goal.color)
    AppCard(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(iconByName(goal.icon), null, tint = tint)
                Text(goal.name, Modifier.weight(1f).padding(start = Spacing.sm), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(goal.percent.toString() + "%", style = MaterialTheme.typography.labelLarge)
            }
            Text(
                Money.formatList(goal.savedPaise) + " of " + Money.formatList(goal.targetPaise) +
                    (if (goal.savedPaise > goal.targetPaise) " (" + Money.formatList(goal.savedPaise - goal.targetPaise) + " extra)" else ""),
                style = MaterialTheme.typography.bodyLarge,
            )
            ProgressBar(goal.fraction, tint)
            Text(
                Goals.statusText(goal, viewModel.today()),
                style = MaterialTheme.typography.bodySmall,
                color = if (Goals.statusText(goal, viewModel.today()) == "Overdue") AppTheme.money.expense else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Goals.timeToReachText(goal, viewModel.today())?.let { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (goal.isActive) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedButton(onClick = { viewModel.startMoney(goal.id, adding = true) }) { Text("Add money") }
                    if (goal.savedPaise > 0) TextButton(onClick = { viewModel.startMoney(goal.id, adding = false) }) { Text("Take back") }
                }
            }
        }
    }
}

/** Add money to a goal or take some back. No money moves between your accounts. */
@Composable
internal fun MoneyDialog(form: MoneyForm, goal: Goal?, viewModel: PlanViewModel) {
    AlertDialog(
        onDismissRequest = viewModel::dismissMoney,
        title = { Text((if (form.adding) "Add money to " else "Take back from ") + (goal?.name ?: "goal")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AmountField(form.amountText, { t -> viewModel.editMoney { it.copy(amountText = t) } }, "Amount")
                AppTextField(form.note, { t -> viewModel.editMoney { it.copy(note = t) } }, "Note (optional)")
                form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text(
                    "This only keeps track of what you've set aside. Your account balances don't change.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = viewModel::saveMoney) { Text(if (form.adding) "Add" else "Take back") } },
        dismissButton = { TextButton(onClick = viewModel::dismissMoney) { Text("Cancel") } },
    )
}

/** Add or change a goal, and see what was set aside (spec 6.2). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GoalEditScreen(viewModel: PlanViewModel, goalId: String?, onDone: () -> Unit) {
    val form by viewModel.goalForm.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val history by viewModel.contributions.collectAsStateWithLifecycle()
    val money by viewModel.money.collectAsStateWithLifecycle()
    var pickingDate by remember { mutableStateOf(false) }
    val f = form?.takeIf { it.id == goalId }
    if (f == null) {
        androidx.compose.runtime.LaunchedEffect(goalId) { if (goalId == null) viewModel.startNewGoal() else viewModel.startEditGoal(goalId) }
        return
    }
    val goal = goals.firstOrNull { it.id == goalId }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (goalId == null) "New goal" else f.name.ifBlank { "Goal" }) },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(f.name, { t -> viewModel.editGoal { it.copy(name = t) } }, "Name, for example New laptop")
            AmountField(f.targetText, { t -> viewModel.editGoal { it.copy(targetText = t) } }, "Target amount")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "By " + (f.targetDate?.format(DAY) ?: "any time"),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                TextButton(onClick = { pickingDate = true }) { Text(if (f.targetDate == null) "Pick a date" else "Change") }
                if (f.targetDate != null) TextButton(onClick = { viewModel.editGoal { it.copy(targetDate = null) } }) { Text("Clear") }
            }
            AmountField(f.planText, { t -> viewModel.editGoal { it.copy(planText = t) } }, "Monthly plan (optional)")
            viewModel.suggestion(f)?.let { plan ->
                val date = f.targetDate!!
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Goals.suggestionText(plan, date, viewModel.today()), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { viewModel.editGoal { it.copy(planText = (plan / 100).toString()) } }) { Text("Use") }
                }
            }
            viewModel.timeToReach(f)?.let { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                "Safe to spend keeps your monthly plan aside until you add that money to the goal.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Icon", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                GOAL_ICONS.forEach { name ->
                    FilterChip(
                        selected = f.icon == name,
                        onClick = { viewModel.editGoal { it.copy(icon = name) } },
                        label = { AppIconView(iconByName(name), name, size = 20.dp) },
                    )
                }
            }
            Text("Colour", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                GOAL_COLORS.forEach { hex ->
                    Box(
                        Modifier.size(36.dp).background(hexColor(hex), CircleShape)
                            .border(if (f.color == hex) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .clickable { viewModel.editGoal { it.copy(color = hex) } },
                    )
                }
            }
            f.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton("Save", onClick = { viewModel.saveGoal(onDone) }, modifier = Modifier.fillMaxWidth())

            if (goal != null) {
                if (goal.isActive) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedButton(onClick = { viewModel.startMoney(goal.id, adding = true) }) { Text("Add money") }
                        if (goal.savedPaise > 0) OutlinedButton(onClick = { viewModel.startMoney(goal.id, adding = false) }) { Text("Take back") }
                    }
                }
                SectionHeading("Set aside")
                if (history.isEmpty()) Text("Nothing yet.", style = MaterialTheme.typography.bodyMedium)
                history.forEach { c ->
                    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(LocalDate.parse(c.date).format(DAY), style = MaterialTheme.typography.bodyMedium)
                            c.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Text(
                            (if (c.amountPaise < 0) "−" else "+") + Money.formatList(kotlin.math.abs(c.amountPaise)),
                            color = if (c.amountPaise < 0) AppTheme.money.expense else AppTheme.money.income,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    when (goal.status) {
                        Goals.ACTIVE -> TextButton(onClick = { viewModel.setGoalStatus(Goals.CANCELLED, onDone) }) { Text("Cancel goal") }
                        else -> TextButton(onClick = { viewModel.setGoalStatus(Goals.ACTIVE, onDone) }) { Text("Make active again") }
                    }
                    TextButton(onClick = { viewModel.deleteGoal(onDone) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = f.targetDate?.atStartOfDay(ZoneOffset.UTC)?.toInstant()?.toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        viewModel.editGoal { it.copy(targetDate = day) }
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
    money?.let { m -> MoneyDialog(m, goals.firstOrNull { it.id == m.goalId }, viewModel) }
}
