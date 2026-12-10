package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.designsystem.LocalBottomBarSpace
import com.darsh.expensetracker.core.designsystem.BottomBarSpace
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** The Transactions tab: one month of entries, grouped by day (spec 2.13). */
@Composable
fun TransactionsScreen(viewModel: ListViewModel, onAdd: () -> Unit, onOpen: (String) -> Unit, onSearch: () -> Unit) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val entries by viewModel.monthEntries.collectAsStateWithLifecycle()
    val refunds by viewModel.monthRefunds.collectAsStateWithLifecycle()
    val today = LocalDate.now()

    Column(Modifier.fillMaxSize()) {
        MonthPicker(month, onPrevious = viewModel::previousMonth, onNext = viewModel::nextMonth, onSearch = onSearch)
        val list = entries ?: return@Column
        if (list.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(Spacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                AppIconView(AppIcon.Transactions, null, size = 56.dp, tint = MaterialTheme.colorScheme.primary)
                Text("Nothing in ${month.format(MONTH)} yet.", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                PrimaryButton(text = "Add your first entry", onClick = onAdd)
            }
            return@Column
        }
        val summary = EntryList.summary(list, refunds)
        LazyColumn(contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = LocalBottomBarSpace.current + 96.dp)) {
            item(key = "totals") {
                Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
                    Total("Spent", Money.formatList(summary.spentPaise), AppTheme.money.expense, Modifier.weight(1f))
                    Total("Income", Money.formatList(summary.incomePaise), AppTheme.money.income, Modifier.weight(1f))
                }
            }
            EntryList.byDay(list).forEach { day ->
                item(key = "d-${day.date}") {
                    Row(Modifier.fillMaxWidth().padding(top = Spacing.md, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Text(EntryList.dayLabel(day.date, today), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        if (day.spentPaise > 0) {
                            Text(
                                "Spent " + Money.formatList(day.spentPaise),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(day.entries, key = { it.id }) { e -> EntryRowView(e, onClick = { onOpen(e.id) }) }
            }
        }
    }
}

private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")

@Composable
internal fun MonthPicker(month: YearMonth, onPrevious: () -> Unit, onNext: () -> Unit, onSearch: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) { AppIconView(AppIcon.Back, "Previous month") }
        Text(month.format(MONTH), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        IconButton(onClick = onNext) {
            // The back arrow turned around, so both arrows match.
            AppIconView(AppIcon.Back, "Next month", modifier = Modifier.graphicsLayer(rotationZ = 180f))
        }
        // Search (spec 2.12).
        if (onSearch != null) IconButton(onClick = onSearch) { AppIconView(AppIcon.Search, "Search") }
    }
}

@Composable
internal fun Total(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
    }
}

