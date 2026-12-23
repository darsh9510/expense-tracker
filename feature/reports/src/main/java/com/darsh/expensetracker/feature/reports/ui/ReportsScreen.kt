package com.darsh.expensetracker.feature.reports.ui

import com.darsh.expensetracker.core.designsystem.LoadingRows
import java.time.YearMonth
import com.darsh.expensetracker.core.designsystem.WheelPicker
import com.darsh.expensetracker.core.designsystem.WheelFrame
import com.darsh.expensetracker.core.common.MonthChoice
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.AlertDialog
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
import com.darsh.expensetracker.feature.reports.domain.ReportTab
import androidx.compose.ui.platform.testTag
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** The Reports tab (v0.5): the period bar, then each report for that period. */
@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    onOpenEntry: (String) -> Unit,
    top: (@Composable () -> Unit)? = null,
    /** A category's own page (spec 13.3). */
    onOpenCategoryPage: (String) -> Unit = {},
    /** Your year in review for a year (spec 18.5). */
    onOpenYearReview: (Int) -> Unit = {},
) {
    val period by viewModel.period.collectAsStateWithLifecycle()
    val report by viewModel.report.collectAsStateWithLifecycle()
    val bankCharges by viewModel.bankCharges.collectAsStateWithLifecycle()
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
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val calendarMonth by viewModel.calendarMonth.collectAsStateWithLifecycle()
    var pickingRange by remember { mutableStateOf(false) }
    var filtering by remember { mutableStateOf(false) }

    // The calendar (spec 5.6) takes over the tab until it's closed.
    if (calendarMonth != null) {
        androidx.activity.compose.BackHandler(onBack = viewModel::closeCalendar)
        androidx.compose.foundation.layout.Box(Modifier.padding(top = LocalTopBarSpace.current, bottom = LocalBottomBarSpace.current)) {
            // Spec 12.2: with one category picked, the line names it; with other filters, it says so.
            val without = when {
                filter.isEmpty -> null
                filter.categories.size == 1 && filter.accounts.isEmpty() && filter.tags.isEmpty() && filter.people.isEmpty() ->
                    categories[filter.categories.first()]?.name ?: "the filtered spending"
                else -> "the filtered spending"
            }
            calendar?.let { (m, list) -> CalendarView(m, list, categories, viewModel::closeCalendar, viewModel::calendarStep, onOpenEntry, without = without) }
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
            onPick = viewModel::open,
            onPickRange = { pickingRange = true },
            filtered = !filter.isEmpty,
            onFilter = { filtering = true },
            onCalendar = viewModel::openCalendar,
            // Export sits by the period now (spec 17.7), with the same two choices.
            canExport = report?.entries?.isNotEmpty() == true && !exporting,
            onCsv = { viewModel.exportCsv(context.applicationContext) },
            onPdf = { viewModel.exportPdf(context.applicationContext) },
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
                // The Year period offers its review (spec 18.5).
                if (r.period.kind == PeriodKind.YEAR && r.entries.isNotEmpty()) YearReviewButton(r.period.start.year, onOpenYearReview)
                // One thing at a time (spec 17.7): Spending, Trend and Net worth. Tap a tab or swipe the page.
                ReportTabs(tab, viewModel::setTab)
                val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = tab.ordinal) { ReportTab.entries.size }
                androidx.compose.runtime.LaunchedEffect(tab) { if (pager.currentPage != tab.ordinal) pager.animateScrollToPage(tab.ordinal) }
                androidx.compose.runtime.LaunchedEffect(pager.settledPage) { viewModel.setTab(ReportTab.at(pager.settledPage)) }
                androidx.compose.foundation.pager.HorizontalPager(
                    state = pager,
                    verticalAlignment = Alignment.Top,
                    pageSpacing = Spacing.md,
                    modifier = Modifier.fillMaxWidth().testTag("report-pages"),
                ) { page ->
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                        when (ReportTab.at(page)) {
                            ReportTab.SPENDING -> {
                                CategorySection(
                                    lines = r.lines, slices = r.slices, entries = r.entries, categories = categories,
                                    showIncome = showIncome, openCategory = openCategory,
                                    onShowIncome = viewModel::showIncome, onOpenCategory = viewModel::openCategory, onOpenEntry = onOpenEntry,
                                    onOpenCategoryPage = onOpenCategoryPage,
                                )
                                bankCharges?.let { b -> BankChargesRow(b) { viewModel.showBankCharges(b.tagId) } }
                                TopSpendsSection(r.top, categories, onOpenEntry)
                            }
                            ReportTab.TREND -> trend?.let { t ->
                                TrendSection(
                                    t, categories, spentLines = r.spentLines,
                                    trendCategory = trendCategory, onPickCategory = viewModel::pickTrendCategory, onOpenPeriod = viewModel::open,
                                )
                                IncomeVsExpenseSection(r.savings, t.savings, r.incomeLines)
                            } ?: LoadingRows(rows = 3)
                            ReportTab.NET_WORTH -> netWorth?.let { NetWorthSection(it, filtered = !filter.isEmpty) } ?: LoadingRows(rows = 3)
                        }
                    }
                }
            } ?: LoadingRows(rows = 4)
        }
        Spacer16()
    }

    if (filtering) FilterSheet(filter, choices, categories, viewModel::toggleFilter, viewModel::setFilter, viewModel::clearFilters, onDismiss = { filtering = false })
    if (pickingRange) RangeDialog(period, onDismiss = { pickingRange = false }, onPick = { s, e -> viewModel.pickRange(s, e).also { if (it == null) pickingRange = false } })
}

/** Week, Month, Year or Custom, with arrows to step through periods (spec 5.1). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodBar(
    period: Period,
    today: LocalDate,
    onKind: (PeriodKind) -> Unit,
    onPick: (Period) -> Unit,
    onPickRange: () -> Unit,
    filtered: Boolean,
    onFilter: () -> Unit,
    onCalendar: () -> Unit,
    canExport: Boolean = false,
    onCsv: () -> Unit = {},
    onPdf: () -> Unit = {},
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
        // No previous and next arrows (D-34): tap the period to pick another with wheels.
        var picking by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(MaterialTheme.shapes.medium)
                    .clickable { if (period.kind == PeriodKind.CUSTOM) onPickRange() else picking = true }
                    .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(period.label(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                AppIconView(AppIcon.ExpandMore, "Pick another", modifier = Modifier.padding(start = Spacing.xs))
            }
            IconButton(onClick = onCalendar) { AppIconView(AppIcon.Calendar, "Calendar") }
            IconButton(onClick = onFilter) {
                AppIconView(AppIcon.Filter, if (filtered) "Filters on" else "Filter", tint = if (filtered) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // Export (spec 5.9), moved here from the end of the page (spec 17.7).
            var exportOpen by remember { mutableStateOf(false) }
            androidx.compose.foundation.layout.Box {
                IconButton(onClick = { exportOpen = true }, enabled = canExport, modifier = Modifier.testTag("report-export")) {
                    AppIconView(AppIcon.Share, "Export")
                }
                androidx.compose.material3.DropdownMenu(expanded = exportOpen, onDismissRequest = { exportOpen = false }) {
                    androidx.compose.material3.DropdownMenuItem(text = { Text("Entries (CSV)") }, onClick = { exportOpen = false; onCsv() })
                    androidx.compose.material3.DropdownMenuItem(text = { Text("This report (PDF)") }, onClick = { exportOpen = false; onPdf() })
                }
            }
        }
        if (picking) PeriodWheels(period, today, onPick = { onPick(it); picking = false }, onClose = { picking = false })
    }
}


/** Wheels for the period (D-34): month and year for a month, year for a year, and a list of weeks for a week. */
@Composable
private fun PeriodWheels(period: Period, today: LocalDate, onPick: (Period) -> Unit, onClose: () -> Unit) {
    val now = com.darsh.expensetracker.core.common.PayMonth.of(today)
    val years = MonthChoice.years(now)
    val weeks = remember(today) { Period.recentWeeks(today) }
    var monthIndex by remember { mutableIntStateOf(period.start.monthValue - 1) }
    var year by remember { mutableIntStateOf(period.start.year.coerceIn(years.first(), years.last())) }
    var week by remember { mutableIntStateOf(weeks.indexOfFirst { it.start == period.start }.let { if (it < 0) weeks.lastIndex else it }) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (period.kind == PeriodKind.WEEK) "Show week" else if (period.kind == PeriodKind.YEAR) "Show year" else "Show month") },
        text = {
            WheelFrame {
                when (period.kind) {
                    PeriodKind.WEEK -> WheelPicker(weeks.map { it.label() }, week, loop = false, name = "Week", widthFactor = 5.2f) { week = it }
                    PeriodKind.YEAR -> WheelPicker(years.map { it.toString() }, years.indexOf(year), loop = false, name = "Year", widthFactor = 2.2f) { year = years[it] }
                    else -> {
                        WheelPicker(MonthChoice.monthNames, monthIndex, loop = true, name = "Month", widthFactor = 3.6f) { monthIndex = it }
                        WheelPicker(years.map { it.toString() }, years.indexOf(year), loop = false, name = "Year", widthFactor = 2.2f) { year = years[it] }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onPick(
                    when (period.kind) {
                        PeriodKind.WEEK -> weeks[week]
                        PeriodKind.YEAR -> Period.of(PeriodKind.YEAR, LocalDate.of(year, 1, 1))
                        else -> Period.of(PeriodKind.MONTH, com.darsh.expensetracker.core.common.PayMonth.start(MonthChoice.pick(year, monthIndex, now)))
                    },
                )
            }) { Text("Show") }
        },
        dismissButton = { TextButton(onClick = { onPick(Period.of(period.kind, today)) }) { Text("Now") } },
    )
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
        // An arrow with the words (spec 17.3); no arrow when the period before had nothing.
        com.darsh.expensetracker.core.designsystem.ChangeLine(
            ReportMath.changeText(change, previousName),
            if (change.beforePaise == 0L) com.darsh.expensetracker.core.common.Arrows.Dir.NONE else com.darsh.expensetracker.core.common.Arrows.of(change.differencePaise),
            style = MaterialTheme.typography.bodyMedium,
        )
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

/** The three tabs of Reports (spec 17.7). Names stay on one line; the row scrolls sideways with a very large font. */
@Composable
private fun ReportTabs(tab: ReportTab, onPick: (ReportTab) -> Unit) {
    androidx.compose.material3.PrimaryScrollableTabRow(
        selectedTabIndex = tab.ordinal,
        edgePadding = 0.dp,
        containerColor = Color.Transparent,
        modifier = Modifier.fillMaxWidth().testTag("report-tabs"),
    ) {
        ReportTab.entries.forEach { t ->
            androidx.compose.material3.Tab(
                selected = tab == t,
                onClick = { onPick(t) },
                text = { Text(t.label, maxLines = 1) },
                modifier = Modifier.testTag("report-tab-${t.name.lowercase()}"),
            )
        }
    }
}
