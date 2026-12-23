package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.style.TextOverflow
import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.GridChoice
import com.darsh.expensetracker.core.designsystem.ChoiceGridSheet
import com.darsh.expensetracker.core.designsystem.PickRowIndent
import com.darsh.expensetracker.core.designsystem.PickRow
import com.darsh.expensetracker.core.designsystem.BigAmountField
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Surface
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Dialog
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
import com.darsh.expensetracker.core.designsystem.FilterChip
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
fun PlanScreen(
    viewModel: PlanViewModel,
    onOpenBudget: (String?) -> Unit,
    onAddGoal: () -> Unit,
    onOpenGoal: (String) -> Unit,
    onOpenRoute: (String) -> Unit,
    /** The "Your money" shortcuts at the top (spec 12.6). */
    top: @Composable () -> Unit = {},
) {
    val view by viewModel.budgetMonth.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val goals by viewModel.goals.collectAsStateWithLifecycle()
    val money by viewModel.money.collectAsStateWithLifecycle()
    val upcoming by viewModel.upcoming.collectAsStateWithLifecycle()
    val accountNames by viewModel.accountNames.collectAsStateWithLifecycle()
    val tax by viewModel.tax.collectAsStateWithLifecycle()
    val yearly by viewModel.yearlyCosts.collectAsStateWithLifecycle()
    var showFinished by remember { mutableStateOf(false) }
    val month = view ?: run {
        LoadingRows(Modifier.padding(top = LocalTopBarSpace.current))
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.md, top = LocalTopBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item { top() }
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
                    "No budgets yet. Set a monthly limit for a category and see what's left.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(sorted, key = { it.categoryId ?: BudgetRepository.ALL }) { s ->
            BudgetCard(s, month.categories.firstOrNull { it.id == s.categoryId }, viewModel, onClick = { onOpenBudget(s.categoryId) },
                share = if (s.categoryId == null) Budgets.overallShare(month.statuses) else null)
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

        // ----- Yearly costs (spec 18.2) -----
        item { YearlyCostsCard(yearly, viewModel.today(), onOpenRoute) }

        // ----- Goals (spec 6.2) -----
        item { SectionHeading("Goals", Modifier.padding(top = Spacing.md)) }
        val active = goals.filter { it.isActive }
        val finished = goals.filter { !it.isActive }
        if (goals.isEmpty()) {
            item {
                Text(
                    "No goals yet. Add one with a target and a date.",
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
private fun BudgetCard(s: BudgetStatus, category: ReportCategoryRow?, viewModel: PlanViewModel, onClick: () -> Unit, share: Budgets.OverallShare? = null) {
    val name = category?.name ?: BudgetRepository.ALL_NAME
    val color = levelColor(s.level)
    AppCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconView(
                    category?.let { iconByName(it.icon) } ?: AppIcon.Plan, null,
                    tint = category?.let { hexColor(it.color) } ?: MaterialTheme.colorScheme.primary,
                )
                Text(name, Modifier.weight(1f).padding(start = Spacing.sm), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = { viewModel.startEdit(s.categoryId, s.plainPaise, s.alertPoints, s.carryOver) }) { Text("Edit") }
            }
            Text(
                Money.formatList(s.spentPaise) + " of " + Money.formatList(s.limitPaise) + " · " + s.percent + "%",
                style = MaterialTheme.typography.bodyLarge,
            )
            BudgetBar(s, viewModel.today())
            share?.let { OverallShareLine(it) }
            PaceText(s, viewModel.today())
            CarryText(s)
            Text(
                Budgets.perDayText(s, viewModel.today()),
                style = MaterialTheme.typography.bodySmall,
                color = if (s.leftPaise < 0) color else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(Budgets.pointsText(s.alertPoints), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Under the overall budget (spec 18.3): how much the category budgets take up, with an arrow when they add up to more. */
@Composable
internal fun OverallShareLine(share: Budgets.OverallShare) {
    com.darsh.expensetracker.core.designsystem.ChangeLine(
        share.text,
        if (share.over) com.darsh.expensetracker.core.common.Arrows.Dir.UP else com.darsh.expensetracker.core.common.Arrows.Dir.NONE,
        MaterialTheme.typography.bodySmall,
        modifier = Modifier.testTag("overall-share"),
        color = if (share.over) com.darsh.expensetracker.core.designsystem.AppTheme.money.expense else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * Add or change a budget, as a full screen like Add entry (Darsh, 10 Dec 2026): the big amount on top, and the category
 * as a row with four quick chips and a sheet of all of them. Everything sits at the top and Save is in the top bar,
 * so nothing jumps when the keyboard changes height (issue 87).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun BudgetDialog(form: BudgetForm, month: BudgetMonth, viewModel: PlanViewModel) {
    val hasOverall = month.statuses.any { it.categoryId == null }
    val allTint = MaterialTheme.colorScheme.primary
    val choices: List<GridChoice> = buildList {
        if (!hasOverall || (!form.isNew && form.startedAs == null)) add(GridChoice(null, BudgetRepository.ALL_NAME, AppIcon.Wallet, allTint))
        // When changing a budget, its own category stays a choice (Darsh, 11 Dec 2026: the category can be changed).
        val own = if (form.isNew) null else month.categories.firstOrNull { it.id == form.startedAs && form.startedAs != null }
        (listOfNotNull(own) + viewModel.freeCategories(month)).forEach { add(GridChoice(it.id, it.name, iconByName(it.icon), hexColor(it.color))) }
    }
    val current = month.categories.firstOrNull { it.id == form.categoryId }
    val currentName = if (form.categoryId == null) BudgetRepository.ALL_NAME else current?.name.orEmpty()
    var picking by remember { mutableStateOf(false) }
    var addingPoint by remember { mutableStateOf(false) }
    // A new budget starts with nothing picked when "All spending" is already taken.
    val picked = form.categoryId != null || choices.any { it.id == null }

    Dialog(onDismissRequest = viewModel::dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                CenterAlignedTopAppBar(
                    title = { Text(if (form.isNew) "New budget" else "Change budget") },
                    navigationIcon = { IconButton(onClick = viewModel::dismiss) { AppIconView(AppIcon.Close, "Close") } },
                    actions = { TextButton(onClick = viewModel::save) { Text("Save", style = MaterialTheme.typography.titleSmall) } },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                )
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    BigAmountField(form.amountText, viewModel::setAmount, Modifier.padding(vertical = Spacing.lg), label = "Monthly limit")
                    // The overall budget: what the category budgets add up to, to pick a matching number (spec 18.3).
                    if (form.categoryId == null && picked) Budgets.categoriesTotalText(month.statuses)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    }
                    form.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
                    AppCard {
                        val chosen = choices.firstOrNull { it.id == form.categoryId }?.takeIf { picked }
                        PickRow(
                            icon = chosen?.icon ?: current?.let { iconByName(it.icon) } ?: AppIcon.Category,
                            tint = chosen?.color ?: current?.let { hexColor(it.color) } ?: allTint,
                            label = "Category",
                            value = chosen?.name ?: if (form.isNew) null else currentName,
                            placeholder = "Pick a category",
                            onClick = { picking = true },
                        )
                        run {
                            FlowRow(
                                Modifier.padding(start = PickRowIndent, end = Spacing.md, bottom = Spacing.sm),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                            ) {
                                Budgets.quickChoices(choices, form.categoryId) { it.id }.forEach { c ->
                                    FilterChip(
                                        selected = picked && form.categoryId == c.id,
                                        onClick = { viewModel.pickCategory(c.id) },
                                        label = { Text(c.name, maxLines = 1, softWrap = false) },
                                    )
                                }
                            }
                        }
                    }
                    // When this budget warns you (spec 10.6).
                    AppCard {
                        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Alert me at", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text("No alerts", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(end = Spacing.sm))
                                Switch(
                                    checked = form.alertPoints.isEmpty(),
                                    onCheckedChange = viewModel::setNoAlerts,
                                    modifier = Modifier.semantics { contentDescription = "No alerts" },
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                                Budgets.chips(form.alertPoints, form.typedPoints).forEach { p ->
                                    FilterChip(
                                        selected = p in form.alertPoints,
                                        onClick = { viewModel.togglePoint(p) },
                                        label = { Text("$p%") },
                                        modifier = Modifier.testTag("alert-point-$p"),
                                    )
                                }
                                // Any percent you like (spec 11.1).
                                FilterChip(
                                    selected = false,
                                    enabled = Budgets.canAddPoint(form.alertPoints),
                                    onClick = { addingPoint = true },
                                    label = { Text("Your own") },
                                    leadingIcon = { AppIconView(AppIcon.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("alert-point-own"),
                                )
                            }
                            Text(Budgets.pointsText(form.alertPoints), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    // Carry what's left into next month (spec 14.2).
                    AppCard {
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(value = form.carryOver, role = Role.Switch, onValueChange = viewModel::setCarryOver)
                                .testTag("budget-carry-over")
                                .padding(Spacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                Text("Carry over", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "What's left this month is added to next month. An overspend is taken off.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(checked = form.carryOver, onCheckedChange = null)
                        }
                    }
                    if (!form.isNew) {
                        Text("A new limit applies from this month. Earlier months keep theirs.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = viewModel::delete) { Text("Remove this budget", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        if (picking) {
            ChoiceGridSheet("Category", choices, form.categoryId, onClose = { picking = false }) { id -> viewModel.pickCategory(id); picking = false }
        }
        if (addingPoint) {
            OwnPointSheet(onClose = { addingPoint = false }, onAdd = { text -> if (viewModel.addOwnPoint(text)) addingPoint = false })
        }
    }
}
