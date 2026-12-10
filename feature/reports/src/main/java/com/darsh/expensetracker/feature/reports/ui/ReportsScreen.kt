package com.darsh.expensetracker.feature.reports.ui

import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.designsystem.LocalBottomBarSpace
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.reports.domain.Change
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The Reports tab (v0.5): the period bar, then each report for that period. */
@Composable
fun ReportsScreen(viewModel: ReportsViewModel, onOpenEntry: (String) -> Unit, top: (@Composable () -> Unit)? = null) {
    val period by viewModel.period.collectAsStateWithLifecycle()
    val report by viewModel.report.collectAsStateWithLifecycle()
    val trend by viewModel.trend.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val showIncome by viewModel.showIncome.collectAsStateWithLifecycle()
    val openCategory by viewModel.openCategory.collectAsStateWithLifecycle()
    val trendCategory by viewModel.trendCategory.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val choices by viewModel.choices.collectAsStateWithLifecycle()
    val calendar by viewModel.calendar.collectAsStateWithLifecycle()
    val netWorth by viewModel.netWorth.collectAsStateWithLifecycle()
    val exporting by viewModel.exporting.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val calendarMonth by viewModel.calendarMonth.collectAsStateWithLifecycle()
    var pickingRange by remember { mutableStateOf(false) }
    var filtering by remember { mutableStateOf(false) }

    // The calendar (spec 5.6) takes over the tab until it's closed.
    if (calendarMonth != null) {
        androidx.activity.compose.BackHandler(onBack = viewModel::closeCalendar)
        androidx.compose.foundation.layout.Box(Modifier.padding(top = LocalTopBarSpace.current, bottom = LocalBottomBarSpace.current)) {
            calendar?.let { (m, list) -> CalendarView(m, list, categories, viewModel::closeCalendar, viewModel::calendarStep, onOpenEntry) }
        }
        return
    }

    // Ends clear of the see-through tab bar (D-31).
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = LocalTopBarSpace.current, bottom = LocalBottomBarSpace.current + Spacing.md)) {
        // The AI review and chat (v0.8) sit above the period bar.
        top?.invoke()
        PeriodBar(
            period = period,
            today = LocalDate.now(),
            onKind = { kind -> viewModel.pickKind(kind); if (kind == PeriodKind.CUSTOM) pickingRange = true },
            onPrevious = viewModel::previous,
            onNext = viewModel::next,
            onPickRange = { pickingRange = true },
            filtered = !filter.isEmpty,
            onFilter = { filtering = true },
            onCalendar = viewModel::openCalendar,
        )
        FilterChips(filter, choices, categories, viewModel::toggleFilter, viewModel::clearFilters)
        Column(Modifier.padding(horizontal = Spacing.md).padding(top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            report?.let { r ->
                if (!filter.isEmpty && r.entries.isEmpty()) {
                    AppCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                            Text("Nothing matches these filters", modifier = Modifier.weight(1f))
                            TextButton(onClick = viewModel::clearFilters) { Text("Clear all") }
                        }
                    }
                }
                HeadlineCard(r.period, r.spent, r.income)
                CategorySection(
                    lines = r.lines, slices = r.slices, entries = r.entries, categories = categories,
                    showIncome = showIncome, openCategory = openCategory,
                    onShowIncome = viewModel::showIncome, onOpenCategory = viewModel::openCategory, onOpenEntry = onOpenEntry,
                )
                trend?.let { t ->
                    TrendSection(
                        t, categories, spentLines = r.spentLines,
                        trendCategory = trendCategory, onPickCategory = viewModel::pickTrendCategory, onOpenPeriod = viewModel::open,
                    )
                }
                TopSpendsSection(r.top, categories, onOpenEntry)
                trend?.let { t -> IncomeVsExpenseSection(r.savings, t.savings, r.incomeLines) }
                netWorth?.let { NetWorthSection(it, filtered = !filter.isEmpty) }
                ExportSection(
                    enabled = r.entries.isNotEmpty() && !exporting,
                    onCsv = { viewModel.exportCsv(context.applicationContext) },
                    onPdf = { viewModel.exportPdf(context.applicationContext) },
                )
            }
        }
        Spacer16()
    }

    if (filtering) FilterSheet(filter, choices, categories, viewModel::toggleFilter, viewModel::clearFilters, onDismiss = { filtering = false })
    if (pickingRange) RangeDialog(period, onDismiss = { pickingRange = false }, onPick = { s, e -> viewModel.pickRange(s, e).also { if (it == null) pickingRange = false } })
}

/** Week, Month, Year or Custom, with arrows to step through periods (spec 5.1). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodBar(
    period: Period,
    today: LocalDate,
    onKind: (PeriodKind) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPickRange: () -> Unit,
    filtered: Boolean,
    onFilter: () -> Unit,
    onCalendar: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            PeriodKind.entries.forEachIndexed { i, kind ->
                SegmentedButton(
                    selected = period.kind == kind,
                    onClick = { onKind(kind) },
                    shape = SegmentedButtonDefaults.itemShape(i, PeriodKind.entries.size),
                    icon = {},
                ) { Text(kind.label) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) { AppIconView(AppIcon.Back, "Previous") }
            Text(
                period.label(),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).then(if (period.kind == PeriodKind.CUSTOM) Modifier.clickable(onClick = onPickRange) else Modifier),
            )
            IconButton(onClick = onNext, enabled = period.hasNext(today)) {
                // The back arrow turned around, so both arrows match.
                AppIconView(AppIcon.Back, "Next", modifier = Modifier.graphicsLayer(rotationZ = 180f))
            }
            IconButton(onClick = onCalendar) { AppIconView(AppIcon.Calendar, "Calendar") }
            IconButton(onClick = onFilter) {
                AppIconView(AppIcon.Filter, if (filtered) "Filters on" else "Filter", tint = if (filtered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Spent and income, each with the change from the period before (spec 5.1). */
@Composable
private fun HeadlineCard(period: Period, spent: Change, income: Change) {
    val today = LocalDate.now()
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Figure("Spent", spent, AppTheme.money.expense, period.previousName())
            Figure("Income", income, AppTheme.money.income, period.previousName())
            if (period.isCurrent(today)) {
                Text(
                    "Figures are " + period.soFarText() + ", compared with all of " + period.previousName() + ".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Figure(label: String, change: Change, color: Color, previousName: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(Money.formatList(change.nowPaise), style = MaterialTheme.typography.headlineSmall, color = color)
        Text(ReportMath.changeText(change, previousName), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Picks a custom range on a calendar. The picker works in UTC midnight millis. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RangeDialog(period: Period, onDismiss: () -> Unit, onPick: (LocalDate, LocalDate) -> String?) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = period.start.toMillis(),
        initialSelectedEndDateMillis = period.end.toMillis(),
    )
    var error by remember { mutableStateOf<String?>(null) }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedStartDateMillis != null,
                onClick = {
                    val s = state.selectedStartDateMillis?.toDate() ?: return@TextButton
                    val e = state.selectedEndDateMillis?.toDate() ?: s
                    error = onPick(s, e)
                },
            ) { Text("Done") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        Column {
            DateRangePicker(state = state, modifier = Modifier.weight(1f, fill = false))
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(Spacing.md)) }
        }
    }
}

@Composable
private fun Spacer16() = androidx.compose.foundation.layout.Spacer(Modifier.height(16.dp))

private fun LocalDate.toMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
