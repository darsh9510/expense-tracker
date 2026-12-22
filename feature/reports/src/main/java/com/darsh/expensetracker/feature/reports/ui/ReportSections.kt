package com.darsh.expensetracker.feature.reports.ui

import com.darsh.expensetracker.feature.reports.domain.Breakdown
import com.darsh.expensetracker.core.designsystem.Dot
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import com.darsh.expensetracker.feature.reports.domain.ReportFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.reports.domain.BreakdownLine
import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
import com.darsh.expensetracker.feature.reports.domain.NetWorth
import com.darsh.expensetracker.feature.reports.domain.Period
import com.darsh.expensetracker.feature.reports.domain.PeriodKind
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.Savings
import com.darsh.expensetracker.feature.reports.domain.SavingsBar
import com.darsh.expensetracker.feature.reports.domain.TopSpend
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("d MMM")
private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM")

/** A bar's label under a trend chart: "Jul", "30 Nov", "2025" or "1". */
internal fun barLabel(p: Period): String = when (p.kind) {
    PeriodKind.MONTH -> p.start.format(MONTH_SHORT)
    PeriodKind.WEEK -> p.start.format(DAY)
    PeriodKind.YEAR -> p.start.year.toString()
    PeriodKind.CUSTOM -> if (p.days == 1L) p.start.dayOfMonth.toString() else p.start.format(DAY)
}

@Composable
internal fun SectionCard(title: String, action: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                action?.invoke()
            }
            content()
        }
    }
}

/**
 * Spending (or income) by category, as a donut and a list (spec 5.2). Tapping a category opens its
 * subcategories; tapping a subcategory, or a category without any, lists its entries.
 */
@Composable
internal fun CategorySection(
    lines: List<BreakdownLine>,
    slices: List<BreakdownLine>,
    entries: List<ReportEntry>,
    categories: Map<String, CategoryInfo>,
    showIncome: Boolean,
    openCategory: String?,
    onShowIncome: (Boolean) -> Unit,
    onOpenCategory: (String?) -> Unit,
    onOpenEntry: (String) -> Unit,
    /** The category's own page (spec 13.3). */
    onOpenCategoryPage: (String) -> Unit = {},
) {
    // The line whose entries are listed: a subcategory, "No subcategory", or a category without subcategories.
    var listed by remember(openCategory, showIncome, lines) { mutableStateOf<BreakdownLine?>(null) }
    val parent = openCategory?.let { categories[it] }
    SectionCard(
        title = when {
            parent != null -> parent.name
            showIncome -> "Income by category"
            else -> "Spending by category"
        },
        action = {
            if (parent != null) Row {
                TextButton(onClick = { onOpenCategoryPage(parent.id) }, modifier = Modifier.testTag("report-category-page")) { Text("Its page") }
                TextButton(onClick = { onOpenCategory(null) }) { Text("All categories") }
            }
            else Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                FilterChip(selected = !showIncome, onClick = { onShowIncome(false) }, label = { Text("Spent") })
                FilterChip(selected = showIncome, onClick = { onShowIncome(true) }, label = { Text("Income") })
            }
        },
    ) {
        if (lines.isEmpty()) {
            Text(if (showIncome) "No income in this period" else "No spending in this period", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        // Labels on the chart itself, and a tapped slice shows in the middle (spec 10.4 item 3).
        var picked by remember(slices) { mutableStateOf<Int?>(null) }
        LabelledDonut(slices, caption = if (showIncome) "Income" else "Spent", selected = picked, onSelect = { picked = it })
        val pickedLine = picked?.let { slices.getOrNull(it) }
        val sliceIds = slices.mapNotNull { it.id }.toSet()
        lines.forEach { line ->
            val inOther = line.id !in sliceIds && slices.any { it.id == null && it.name == Breakdown.OTHER }
            val dot = if (inOther) hexColor(Breakdown.OTHERS_COLOR) else hexColor(line.color)
            val highlighted = pickedLine != null && (pickedLine.id == line.id && pickedLine.name == line.name || (pickedLine.name == Breakdown.OTHER && pickedLine.id == null && inOther))
            val hasSubs = parent == null && categories.values.any { it.parentId == line.id && !it.isDeleted }
            BreakdownRow(line, dot, highlighted, onClick = {
                when {
                    hasSubs -> onOpenCategory(line.id)
                    else -> listed = if (listed == line) null else line
                }
            })
            if (listed == line) {
                val mine = entries.filter { e ->
                    if (parent == null) e.categoryId == line.id else e.categoryId == parent.id && e.subcategoryId == line.id
                }.filter { it.type == (if (showIncome) ReportEntry.TYPE_INCOME else ReportEntry.TYPE_EXPENSE) || (showIncome && it.isCashback) }
                    .sortedByDescending { it.date }
                mine.forEach { e -> EntryRow(e, categories, onClick = { onOpenEntry(e.id) }) }
            }
        }
    }
}

@Composable
private fun BreakdownRow(line: BreakdownLine, dot: Color, highlighted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (highlighted) dot.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick).padding(vertical = Spacing.xs, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The dot matches the row's slice in the chart (grey when it's inside Other).
        Dot(dot, Modifier.padding(end = Spacing.xs))
        AppIconView(categoryIcon(line.icon), null, tint = hexColor(line.color), modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f).padding(start = Spacing.sm)) {
            Text(line.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            com.darsh.expensetracker.core.designsystem.ChangeLine(changeShort(line.changePaise), com.darsh.expensetracker.core.common.Arrows.of(line.changePaise), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Money.formatList(line.paise), style = MaterialTheme.typography.bodyLarge)
            Text("${line.percent}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "₹600 more than before", "₹200 less than before" or "Same as before". */
private fun changeShort(paise: Long): String = when {
    paise > 0 -> Money.formatList(paise) + " more than before"
    paise < 0 -> Money.formatList(-paise) + " less than before"
    else -> "Same as before"
}

@Composable
internal fun EntryRow(e: ReportEntry, categories: Map<String, CategoryInfo>, onClick: () -> Unit, refundedPaise: Long = 0L) {
    val cat = e.categoryId?.let { categories[it] }
    val sub = e.subcategoryId?.let { categories[it] }
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(e.note?.takeIf { it.isNotBlank() } ?: sub?.name ?: cat?.name ?: "Entry", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(cat?.name, LocalDate.parse(e.date).format(DAY)).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(Money.formatList(e.mySharePaise - refundedPaise), style = MaterialTheme.typography.bodyMedium)
            if (refundedPaise > 0) {
                Text(Money.formatList(e.mySharePaise) + ", " + Money.formatList(refundedPaise) + " refunded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Spending over time, for everything or one category (spec 5.3). */
@Composable
internal fun TrendSection(
    trend: ReportsViewModel.Trend,
    categories: Map<String, CategoryInfo>,
    spentLines: List<BreakdownLine>,
    trendCategory: String?,
    onPickCategory: (String?) -> Unit,
    onOpenPeriod: (Period) -> Unit,
) {
    SectionCard("Trend") {
        // All spending, or one of the categories with spending (plus the picked one).
        val choices = (listOfNotNull(trendCategory) + spentLines.mapNotNull { it.id }).distinct()
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            FilterChip(selected = trendCategory == null, onClick = { onPickCategory(null) }, label = { Text("All spending") })
            choices.forEach { id ->
                FilterChip(selected = trendCategory == id, onClick = { onPickCategory(id) }, label = { Text(categories[id]?.name ?: "Unknown") })
            }
        }
        val bars = trend.bars
        Bars(
            seriesValues = listOf(bars.map { it.paise ?: 0L }),
            colors = listOf(AppTheme.money.expense),
            labels = bars.map { barLabel(it.period) },
            lastIsCurrent = bars.lastOrNull()?.isCurrent == true,
            average = trend.average,
            onTap = { i -> bars.getOrNull(i)?.let { onOpenPeriod(it.period) } },
        )
        Text("Tap a bar to open that period.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The biggest expenses of the period (spec 5.4). */
@Composable
internal fun TopSpendsSection(top: List<TopSpend>, categories: Map<String, CategoryInfo>, onOpenEntry: (String) -> Unit) {
    var all by remember(top) { mutableStateOf(false) }
    SectionCard(
        title = "Top spends",
        action = { if (top.size > TOP) TextButton(onClick = { all = !all }) { Text(if (all) "Show fewer" else "See all") } },
    ) {
        if (top.isEmpty()) {
            Text("No spending in this period", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@SectionCard
        }
        (if (all) top else top.take(TOP)).forEach { t -> EntryRow(t.entry, categories, onClick = { onOpenEntry(t.entry.id) }, refundedPaise = t.refundedPaise) }
    }
}

private const val TOP = 10

/** Income, spent, saved and the savings rate, with the last periods side by side (spec 5.5). */
@Composable
internal fun IncomeVsExpenseSection(now: Savings, bars: List<SavingsBar>, incomeLines: List<BreakdownLine>) {
    SectionCard("Income vs spending") {
        Row(Modifier.fillMaxWidth()) {
            Figure("Income", Money.formatList(now.incomePaise), AppTheme.money.income, Modifier.weight(1f))
            Figure("Spent", Money.formatList(now.spentPaise), AppTheme.money.expense, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Figure(
                "Saved", Money.formatList(now.savedPaise),
                if (now.savedPaise < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, Modifier.weight(1f),
            )
            Figure("Savings rate", now.rateText, if (now.savedPaise < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
        }
        Bars(
            seriesValues = listOf(bars.map { it.savings?.incomePaise ?: 0L }, bars.map { it.savings?.spentPaise ?: 0L }),
            colors = listOf(AppTheme.money.income, AppTheme.money.expense),
            labels = bars.map { barLabel(it.period) },
            lastIsCurrent = bars.lastOrNull()?.isCurrent == true,
            amountsOnBars = false,
        )
        // Two bars a month are too narrow for their amounts (Darsh, 11 Dec 2026), so each month's money in, money
        // out and savings rate are written in rows under its month instead.
        BarRow(bars.map { it.savings?.incomePaise?.let(ReportFormat::compact) }, AppTheme.money.income)
        BarRow(bars.map { it.savings?.spentPaise?.let(ReportFormat::compact) }, AppTheme.money.expense)
        BarRow(bars.map { it.savings?.rateText }, MaterialTheme.colorScheme.onSurfaceVariant)
        if (incomeLines.isNotEmpty()) {
            Text("Income by category", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            incomeLines.forEach { l ->
                Row(Modifier.fillMaxWidth()) {
                    Text(l.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(Money.formatList(l.paise), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

/** One line of small figures, one under each bar. */
@Composable
private fun BarRow(texts: List<String?>, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth()) {
        texts.forEach { t ->
            Text(
                t ?: " ",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                softWrap = false,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Figure(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
    }
}

/** What you're worth now, its parts, and the last 12 month ends (spec 5.7). Filters don't apply here. */
@Composable
internal fun NetWorthSection(history: List<Pair<java.time.YearMonth, NetWorth>>, filtered: Boolean) {
    val now = history.lastOrNull()?.second ?: return
    val last = history.getOrNull(history.size - 2)?.second
    SectionCard("Net worth") {
        Text(
            Money.formatList(now.totalPaise),
            style = MaterialTheme.typography.headlineSmall,
            color = if (now.totalPaise < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
        if (last != null) {
            val diff = now.totalPaise - last.totalPaise
            com.darsh.expensetracker.core.designsystem.ChangeLine(
                dir = com.darsh.expensetracker.core.common.Arrows.of(diff),
                text = when {
                    diff > 0 -> Money.formatList(diff) + " more than at the end of last month"
                    diff < 0 -> Money.formatList(-diff) + " less than at the end of last month"
                    else -> "The same as at the end of last month"
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Part("Cash, bank and UPI", now.cashAndBankPaise, plus = true)
        Part("Investments (amount put in)", now.investmentsPaise, plus = true)
        Part("Owed to you", now.owedToYouPaise, plus = true)
        Part("Card dues", now.cardDuesPaise, plus = false)
        Part("You owe", now.youOwePaise, plus = false)
        Line(history.map { it.second.totalPaise }, history.map { it.first.format(MONTH_SHORT) }, MaterialTheme.colorScheme.primary)
        if (filtered) Text("Filters don't change net worth: it's all your money.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Part(label: String, paise: Long, plus: Boolean) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text((if (plus) "" else "− ") + Money.formatList(paise), style = MaterialTheme.typography.bodyMedium)
    }
}

/** CSV of the entries, or this report as a PDF, through the share sheet (spec 5.9). Off when the period is empty. */
@Composable
internal fun ExportSection(enabled: Boolean, onCsv: () -> Unit, onPdf: () -> Unit) {
    SectionCard("Export") {
        Text(
            if (enabled) "For the period and filters picked above." else "Nothing to export in this period.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            com.darsh.expensetracker.core.designsystem.SecondaryButton("Entries (CSV)", onCsv, Modifier.weight(1f), enabled = enabled)
            com.darsh.expensetracker.core.designsystem.SecondaryButton("This report (PDF)", onPdf, Modifier.weight(1f), enabled = enabled)
        }
    }
}
