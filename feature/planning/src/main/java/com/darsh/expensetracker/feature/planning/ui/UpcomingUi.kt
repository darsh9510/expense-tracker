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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.MoneyFlow
import com.darsh.expensetracker.core.common.Upcoming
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
            val sub = listOfNotNull(showDate?.let { Planner.dayLabel(item.date, it) }, accountName).joinToString(" · ")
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
                "Nothing due. Card payments, subscriptions, SIPs and recurring entries show here.",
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

/** The next few items on Home, with See all (spec 6.4). Home sets how far ahead and how many (spec 11.2). */
@Composable
fun UpcomingPreview(viewModel: PlanViewModel, onOpen: (String) -> Unit, onSeeAll: () -> Unit, days: Int = 30, count: Int = 3) {
    val items by viewModel.upcoming.collectAsStateWithLifecycle()
    val names by viewModel.accountNames.collectAsStateWithLifecycle()
    val today = viewModel.today()
    val list = (items ?: return).filter { !it.date.isAfter(today.plusDays(days.toLong())) }
    if (list.isEmpty()) return
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Coming up", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                TextButton(onClick = onSeeAll) { Text("See all") }
            }
            list.take(count).forEach { UpcomingRow(it, it.accountId?.let(names::get), onOpen, showDate = today) }
        }
    }
}
