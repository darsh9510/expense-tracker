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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
import com.darsh.expensetracker.core.common.UpcomingKind
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.domain.Planner
import java.time.LocalDate

/** One upcoming line: icon, name, the account it comes from, and the amount (spec 6.4). */
@Composable
internal fun UpcomingRow(item: Upcoming, accountName: String?, onOpen: (String) -> Unit, showDate: LocalDate? = null) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = item.openRoute != null, onClickLabel = "Open") { item.openRoute?.let(onOpen) }.padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(iconByName(item.icon), null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(horizontal = Spacing.sm)) {
            Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            val sub = listOfNotNull(showDate?.let { Planner.dayLabel(item.date, it) }, if (item.kind == UpcomingKind.PLANNED) "Planned" else null, accountName).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            (if (item.flow == MoneyFlow.IN) "+" else "") + Money.formatList(item.amountPaise),
            color = when (item.flow) {
                MoneyFlow.IN -> AppTheme.money.income
                MoneyFlow.OUT -> AppTheme.money.expense
                MoneyFlow.MOVE -> MaterialTheme.colorScheme.onSurface
            },
        )
        // Records the payment the right way for this kind of bill (spec 14.3).
        item.payRoute?.let { pay ->
            TextButton(onClick = { onOpen(pay) }, modifier = Modifier.padding(start = Spacing.xs).testTag("upcoming-paid-${item.refId}")) {
                Text("Paid")
            }
        }
    }
}

/** The "Next 30 days" list on the Plan tab, grouped by day. */
@Composable
internal fun UpcomingSection(items: List<Upcoming>, names: Map<String, String>, today: LocalDate, onOpen: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeading("Next 30 days", Modifier.weight(1f))
            if (items.isNotEmpty()) Text(Money.formatList(Planner.totalOut(items)) + " going out", style = MaterialTheme.typography.labelLarge)
        }
        if (items.isEmpty()) {
            Text(
                "Nothing due. Card payments, subscriptions, SIPs, recurring and planned entries show here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items.groupBy { it.date }.forEach { (date, list) ->
            Text(Planner.dayLabel(date, today), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = Spacing.sm))
            list.forEach { UpcomingRow(it, it.accountId?.let(names::get), onOpen) }
        }
    }
}

/**
 * Coming up on Home (spec 6.4), calm since spec 17.1: the next bill's amount and one line; tap for a sheet with the
 * next few (Home sets how far ahead and how many, spec 11.2), each with Paid. [canOpen] is false in the Home editor.
 */
@Composable
fun UpcomingPreview(viewModel: PlanViewModel, onOpen: (String) -> Unit, onSeeAll: () -> Unit, days: Int = 30, count: Int = 3, canOpen: () -> Boolean = { true }) {
    val items by viewModel.upcoming.collectAsStateWithLifecycle()
    val names by viewModel.accountNames.collectAsStateWithLifecycle()
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val today = viewModel.today()
    val list = (items ?: run { com.darsh.expensetracker.core.designsystem.LoadingCard(96.dp); return }).filter { !it.date.isAfter(today.plusDays(days.toLong())) }
    if (list.isEmpty()) return
    val next = list.first()
    com.darsh.expensetracker.core.designsystem.SummaryCard(
        title = "Coming up",
        main = (if (next.flow == MoneyFlow.IN) "+" else "") + Money.formatList(next.amountPaise),
        line = com.darsh.expensetracker.core.common.HomeLines.upcoming(next.name, next.date, today, list.size - 1, days),
        tag = "home-upcoming",
        onOpen = { if (canOpen()) open = true },
    )
    if (open) com.darsh.expensetracker.core.designsystem.HomeSheet(
        title = "Coming up", tag = "upcoming-sheet", onClose = { open = false },
        seeAll = "All on Plan", onSeeAll = onSeeAll,
        subtitle = "The next $days days",
    ) {
        // A row or its Paid button opens a page: the sheet closes first, so Back lands on Home.
        list.take(count).forEach { UpcomingRow(it, it.accountId?.let(names::get), { r -> open = false; onOpen(r) }, showDate = today) }
    }
}
