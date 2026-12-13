package com.darsh.expensetracker.feature.planning.ui

import com.darsh.expensetracker.core.designsystem.EntryHold

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.data.BudgetRepository
import com.darsh.expensetracker.feature.planning.domain.Budgets
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("EEE d MMM")

/** This month's spending that counts towards one budget (spec 6.1), newest first. Tap an entry to open it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetDetailScreen(
    viewModel: PlanViewModel,
    categoryId: String?,
    onBack: () -> Unit,
    onOpenEntry: (String) -> Unit,
    /** The category's own page (spec 13.3). */
    onOpenCategory: (String) -> Unit = {},
) {
    val view by viewModel.budgetMonth.collectAsStateWithLifecycle()
    val month = view
    val category = month?.categories?.firstOrNull { it.id == categoryId }
    val name = category?.name ?: BudgetRepository.ALL_NAME
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("$name budget") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = {
                    if (categoryId != null) {
                        IconButton(onClick = { onOpenCategory(categoryId) }, modifier = Modifier.testTag("budget-category-page")) {
                            AppIconView(AppIcon.Category, "Open $name's page")
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (month == null) return@Scaffold
        val status = month.statuses.firstOrNull { it.categoryId == categoryId }
        val counted = month.entries
            .filter { it.type == Budgets.TYPE_EXPENSE || (it.type == Budgets.TYPE_REFUND && it.refundOfId != null) }
            .filter { categoryId == null || it.categoryId == categoryId }
            .sortedWith(compareByDescending<com.darsh.expensetracker.core.database.dao.ReportEntryRow> { it.reportDate }.thenByDescending { it.date })
        val names = month.categories.associate { it.id to it.name }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            if (status != null) {
                item {
                    AppCard(Modifier.fillMaxWidth().padding(bottom = Spacing.sm)) {
                        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            Text(Money.formatList(status.spentPaise) + " of " + Money.formatList(status.limitPaise), style = MaterialTheme.typography.headlineSmall)
                            BudgetBar(status, viewModel.today())
                            PaceText(status, viewModel.today(), MaterialTheme.typography.bodyMedium)
                            CarryText(status, MaterialTheme.typography.bodyMedium)
                            Text(Budgets.perDayText(status, viewModel.today()), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (counted.isEmpty()) item { Text("Nothing spent here this month.", style = MaterialTheme.typography.bodyLarge) }
            items(counted, key = { it.id }) { e ->
                val isRefund = e.type == Budgets.TYPE_REFUND
                val label = e.note?.takeIf { it.isNotBlank() }
                    ?: (e.subcategoryId?.let(names::get) ?: e.categoryId?.let(names::get) ?: "Entry")
                // Press and hold: Add again, Edit, Move to Trash (spec 12.7).
                EntryHold(e.id, canAddAgain = !isRefund, onClick = { onOpenEntry(e.id) }) { taps ->
                Row(
                    Modifier.fillMaxWidth().then(taps).padding(vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            LocalDate.parse(e.date).format(DAY) + (if (isRefund) " · refund" else "") +
                                (if (categoryId == null) e.categoryId?.let(names::get)?.let { " · $it" }.orEmpty() else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        (if (isRefund) "−" else "") + Money.formatList(e.mySharePaise),
                        color = if (isRefund) AppTheme.money.income else AppTheme.money.expense,
                    )
                }
                }
            }
        }
    }
}
