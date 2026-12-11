package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.designsystem.BottomBarSpace
import com.darsh.expensetracker.feature.transactions.domain.Income
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.ProgressLine
import com.darsh.expensetracker.core.designsystem.StatTile
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.EntryList
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/**
 * Home (spec 2.13), in look C (spec 9.6b): the hero card (Safe to spend), this month's spending and income,
 * where the money went, account balances and the last 5 entries. Meant to sit inside a scrolling column.
 */
@Composable
fun HomeContent(
    viewModel: ListViewModel,
    onOpenAccounts: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onSeeAll: () -> Unit,
    /** Opens the Where it went page with every category (spec 10.4 item 4). */
    onOpenWhereItWent: () -> Unit = {},
    /** Your salary as a line under the income total (spec 4.7). Off until v0.4 is released. */
    showIncomeLines: Boolean = true,
    /** The big card at the top, such as Safe to spend (spec 6.3). */
    hero: @Composable () -> Unit = {},
    /** Cards from other features shown under the month's totals, such as bills coming up (spec 6.4). */
    belowTotals: @Composable () -> Unit = {},
) {
    val thisMonth by viewModel.thisMonth.collectAsStateWithLifecycle()
    val thisMonthRefunds by viewModel.thisMonthRefunds.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val cardLines by viewModel.cardLines.collectAsStateWithLifecycle()
    val summary = EntryList.summary(thisMonth, thisMonthRefunds)
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Spacer(Modifier.height(LocalTopBarSpace.current))
        hero()

        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val month = YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM"))
            StatTile("Spent in $month", Money.formatList(summary.spentPaise), AppTheme.money.expense, Modifier.weight(1f))
            StatTile("Earned in $month", Money.formatList(summary.incomePaise), AppTheme.money.income, Modifier.weight(1f))
        }
        if (showIncomeLines) {
            val salary = thisMonth.filter { it.type == "INCOME" && it.categoryId == Income.SALARY_CATEGORY }.sumOf { it.amountPaise }
            if (salary > 0) {
                Text("Salary " + Money.formatList(salary), style = MaterialTheme.typography.bodySmall, color = grey,
                    modifier = Modifier.fillMaxWidth().padding(start = Spacing.md), textAlign = TextAlign.End)
            }
        }

        if (summary.topCategories.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionHeading("Where it went", Modifier.weight(1f))
                TextButton(onClick = onOpenWhereItWent) { Text("See all") }
            }
            AppCard(Modifier.clickable(onClick = onOpenWhereItWent)) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val most = summary.topCategories.maxOf { it.paise }.coerceAtLeast(1)
                    summary.topCategories.forEach { c ->
                        val color = hexColor(c.color ?: "#78909C")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconBubble(categoryIcon(c.icon ?: "Category"), color, size = 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(c.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f),
                                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(Money.formatList(c.paise), style = MaterialTheme.typography.titleSmall)
                                }
                                ProgressLine(c.paise.toFloat() / most, color, Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }

        belowTotals()

        SectionHeading("Accounts")
        if (accounts.isEmpty()) {
            TextButton(onClick = onOpenAccounts) { Text("Add your accounts to see balances here") }
        } else {
            AppCard(Modifier.clickable(onClick = onOpenAccounts)) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    accounts.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(a.name, style = MaterialTheme.typography.bodyLarge)
                                cardLines[a.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = grey) }
                            }
                            Text(
                                Money.formatList(a.balancePaise),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (a.balancePaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Total", style = MaterialTheme.typography.titleSmall, color = grey, modifier = Modifier.weight(1f))
                        Text(Money.formatList(accounts.sumOf { it.balancePaise }), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeading("Latest", modifier = Modifier.weight(1f))
            if (recent.isNotEmpty()) TextButton(onClick = onSeeAll, modifier = Modifier.padding(top = Spacing.sm)) { Text("See all") }
        }
        if (recent.isEmpty()) {
            AppCard {
                Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                    IconBubble(AppIcon.Add, MaterialTheme.colorScheme.primary, size = 48.dp)
                    Text("No entries yet", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = Spacing.sm))
                    Text("Tap + to add your first one.", color = grey, style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            AppCard {
                Column(Modifier.padding(vertical = Spacing.xs, horizontal = Spacing.xs)) {
                    recent.forEach { e -> EntryRowView(e, onClick = { onOpenEntry(e.id) }) }
                }
            }
        }
        BottomBarSpace()
    }
}
