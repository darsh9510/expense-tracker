package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.EmptyState
import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.common.MonthChoice
import com.darsh.expensetracker.core.designsystem.WheelPicker
import com.darsh.expensetracker.core.designsystem.WheelFrame
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.testTag
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import com.darsh.expensetracker.feature.transactions.domain.TotalFilter

/** The Transactions tab: one month of entries, grouped by day (spec 2.13). */
@Composable
fun TransactionsScreen(
    viewModel: ListViewModel,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    /** Safe to spend this month, the same figure as Home (spec 10.4 item 1). Null while loading. */
    safeToSpendPaise: Long? = null,
) {
    val month by viewModel.month.collectAsStateWithLifecycle()
    val entries by viewModel.monthEntries.collectAsStateWithLifecycle()
    val refunds by viewModel.monthRefunds.collectAsStateWithLifecycle()
    val today = LocalDate.now()
    // Tapping Spent or Income shows only those entries (spec 10.4 item 5).
    var filter by rememberSaveable { mutableStateOf<TotalFilter?>(null) }

    Column(Modifier.fillMaxSize().padding(top = LocalTopBarSpace.current)) {
        // Search moved up to the top bar, the same place on every tab (spec 12.6).
        MonthPicker(month, onPick = viewModel::setMonth)
        val list = entries ?: run { LoadingRows(); return@Column }
        if (list.isEmpty()) {
            EmptyState(AppIcon.NavEntries, "Nothing in ${month.format(MONTH)} yet. Every expense, income and transfer you add shows here.",
                actionLabel = "Add entry", onAction = onAdd)
            return@Column
        }
        val summary = EntryList.summary(list, refunds)
        LazyColumn(contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = LocalBottomBarSpace.current + 96.dp)) {
            item(key = "totals") {
                Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
                    Total(
                        "Spent", Money.formatList(summary.spentPaise), AppTheme.money.expense, Modifier.weight(1f).testTag("total-spent"),
                        selected = filter == TotalFilter.SPENT, onClick = { filter = TotalFilter.tap(filter, TotalFilter.SPENT) },
                    )
                    Total(
                        "Income", Money.formatList(summary.incomePaise), AppTheme.money.income, Modifier.weight(1f).testTag("total-income"),
                        selected = filter == TotalFilter.INCOME, onClick = { filter = TotalFilter.tap(filter, TotalFilter.INCOME) },
                    )
                    EntryList.thirdTotal(month, YearMonth.now(), summary, safeToSpendPaise)?.let { t ->
                        val color = when {
                            t.label == "Over by" || t.paise < 0 -> AppTheme.money.expense
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Total(t.label, Money.formatList(t.paise), color, Modifier.weight(1f).testTag("third-total"))
                    }
                }
            }
            val shown = EntryList.filtered(list, filter)
            filter?.let { f ->
                item(key = "filter") {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Showing ${f.label} only",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { filter = null }, modifier = Modifier.testTag("filter-show-all")) { Text("Show all") }
                    }
                    if (shown.isEmpty()) {
                        Text(
                            "No ${f.label} in ${month.format(MONTH)}.",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(vertical = Spacing.lg),
                        )
                    }
                }
            }
            EntryList.byDay(shown).forEach { day ->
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
                // New rows fade in and deleted ones fold away (spec 9.6).
                items(day.entries, key = { it.id }) { e -> Box(Modifier.animateItem()) { EntryRowView(e, onClick = { onOpen(e.id) }) } }
            }
        }
    }
}

private val MONTH: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")

/**
 * The month shown on Entries, with its year (D-33). Tap it to pick another month with wheels.
 * There are no previous and next arrows, and no future months.
 */
@Composable
internal fun MonthPicker(month: YearMonth, onPick: (YearMonth) -> Unit, onSearch: (() -> Unit)? = null) {
    var picking by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(MaterialTheme.shapes.medium).clickable { picking = true }.padding(horizontal = Spacing.sm, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(month.format(MONTH), style = MaterialTheme.typography.titleLarge)
            AppIconView(AppIcon.ExpandMore, "Pick a month", modifier = Modifier.padding(start = Spacing.xs))
        }
        Box(Modifier.weight(1f))
        // Search (spec 2.12).
        if (onSearch != null) IconButton(onClick = onSearch) { AppIconView(AppIcon.Search, "Search") }
    }
    if (picking) {
        val now = YearMonth.now()
        val years = MonthChoice.years(now)
        var monthIndex by remember { mutableIntStateOf(month.monthValue - 1) }
        var year by remember { mutableIntStateOf(month.year) }
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("Show month") },
            text = {
                WheelFrame {
                    WheelPicker(MonthChoice.monthNames, month.monthValue - 1, loop = true, name = "Month", widthFactor = 3.6f) { monthIndex = it }
                    WheelPicker(years.map { it.toString() }, years.indexOf(month.year).coerceAtLeast(0), loop = false, name = "Year", widthFactor = 2.2f) { year = years[it] }
                }
            },
            confirmButton = {
                TextButton(onClick = { onPick(MonthChoice.pick(year, monthIndex, now)); picking = false }) { Text("Show") }
            },
            dismissButton = {
                TextButton(onClick = { onPick(now); picking = false }) { Text("This month") }
            },
        )
    }
}

@Composable
internal fun Total(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val tappable = if (onClick == null) modifier else modifier
        .padding(end = Spacing.xs)
        .clip(MaterialTheme.shapes.medium)
        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
        .selectable(selected = selected, role = Role.Tab, onClick = onClick)
        .heightIn(min = 48.dp)
        .padding(horizontal = Spacing.xs, vertical = 2.dp)
    Column(tappable) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, maxLines = 1)
    }
}

