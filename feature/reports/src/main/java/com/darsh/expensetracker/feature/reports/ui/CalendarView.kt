package com.darsh.expensetracker.feature.reports.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.reports.domain.CalendarDay
import com.darsh.expensetracker.feature.reports.domain.CalendarMonth
import com.darsh.expensetracker.feature.reports.domain.CategoryInfo
import com.darsh.expensetracker.feature.reports.domain.ReportEntry
import com.darsh.expensetracker.feature.reports.domain.ReportFormat
import com.darsh.expensetracker.feature.reports.domain.ReportMath
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")
private val DAY_TITLE = DateTimeFormatter.ofPattern("EEEE, d MMMM")
private val WEEKDAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

/** A month calendar of daily spending, shaded by amount; tap a day for its entries (spec 5.6). */
@Composable
internal fun CalendarView(
    month: CalendarMonth,
    entries: List<ReportEntry>,
    categories: Map<String, CategoryInfo>,
    onBack: () -> Unit,
    onStep: (Long) -> Unit,
    onOpenEntry: (String) -> Unit,
    /** The filter's name for the no-spend line, or null with no filters (spec 12.2). */
    without: String? = null,
) {
    var picked by remember(month.month) { mutableStateOf<LocalDate?>(null) }
    val today = LocalDate.now()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { AppIconView(AppIcon.Close, "Close calendar") }
            IconButton(onClick = { onStep(-1) }) { AppIconView(AppIcon.Back, "Previous month") }
            Text(month.month.format(MONTH), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconButton(onClick = { onStep(1) }, enabled = month.month.isBefore(com.darsh.expensetracker.core.common.PayMonth.of(today))) {
                AppIconView(AppIcon.Back, "Next month", modifier = Modifier.graphicsLayer(rotationZ = 180f))
            }
        }
        // Spec 12.2: how many no-spend days, above the calendar.
        com.darsh.expensetracker.feature.reports.domain.NoSpend.line(month, today, without)?.let { line ->
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.fillMaxWidth().padding(bottom = Spacing.sm).testTag("no-spend-line"),
                textAlign = TextAlign.Center,
            )
        }
        Row(Modifier.fillMaxWidth()) {
            WEEKDAYS.forEach { Text(it, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        month.weeks.forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(Modifier.weight(1f).aspectRatio(0.8f).padding(2.dp)) {
                        if (day != null) DayCell(day, selected = day.date == picked, onClick = { picked = if (picked == day.date) null else day.date })
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm)) {
            Column(Modifier.weight(1f)) {
                Text("This month", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Money.formatList(month.totalPaise), style = MaterialTheme.typography.titleLarge, color = AppTheme.money.expense)
            }
            Column(Modifier.weight(1f)) {
                Text("Daily average", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Money.formatList(month.dailyAveragePaise), style = MaterialTheme.typography.titleLarge)
            }
        }
        picked?.let { date ->
            val mine = entries.filter { it.day == date }.sortedByDescending { it.amountPaise }
            Text(date.format(DAY_TITLE), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.sm))
            Text(
                "Spent " + Money.formatList(maxOf(0L, ReportMath.spent(mine))) + " · Income " + Money.formatList(ReportMath.income(mine)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val noSpend = month.weeks.flatten().firstOrNull { it?.date == date }?.noSpend == true
            if (noSpend && mine.isEmpty()) Text("Nothing spent on this day", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Spacing.sm))
            else if (mine.isEmpty()) Text("Nothing on this day", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = Spacing.sm))
            mine.forEach { e -> EntryRow(e, categories, onClick = { onOpenEntry(e.id) }) }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(bottom = Spacing.lg))
    }
}

@Composable
private fun DayCell(day: CalendarDay, selected: Boolean, onClick: () -> Unit) {
    val expense = AppTheme.money.expense
    val shape = RoundedCornerShape(6.dp)
    val bg = if (day.spentPaise > 0) expense.copy(alpha = 0.12f + 0.6f * day.shade) else MaterialTheme.colorScheme.surface
    Column(
        Modifier.fillMaxSize()
            .background(bg, shape)
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape) else Modifier)
            .testTag(if (day.noSpend) "no-spend-${day.date}" else "day-${day.date}")
            .clickable(enabled = !day.isFuture, onClick = onClick)
            .padding(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        // A no-spend day gets a ring in the accent colour around its date (spec 12.2).
        Text(
            day.date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = if (day.isFuture) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = if (day.noSpend) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 5.dp, vertical = 1.dp)
            else Modifier,
        )
        if (day.spentPaise > 0) Text(ReportFormat.compact(day.spentPaise), fontSize = 10.sp, maxLines = 1, color = MaterialTheme.colorScheme.onSurface)
    }
}
