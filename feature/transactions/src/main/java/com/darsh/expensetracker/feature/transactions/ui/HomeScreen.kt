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
import com.darsh.expensetracker.core.common.HomeCard
import com.darsh.expensetracker.core.common.HomeLayout
import com.darsh.expensetracker.core.common.HomeOptions
import com.darsh.expensetracker.core.common.HomePeriod
import androidx.compose.material3.OutlinedButton
import java.time.format.DateTimeFormatter

/**
 * Home (spec 2.13), in look C (spec 9.6b), drawn from your Home layout (spec 11.2): each card you turned on, in your
 * order, with its own options. Cards from other features (Safe to spend, Coming up, Budgets, People, Goals) come in
 * [otherCards]. Meant to sit inside a scrolling column.
 */
@Composable
fun HomeContent(
    viewModel: ListViewModel,
    onOpenAccounts: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onSeeAll: () -> Unit,
    /** Opens the Where it went page with every category (spec 10.4 item 4). */
    onOpenWhereItWent: () -> Unit = {},
    /** Opens Customize Home (spec 11.2). */
    onCustomize: () -> Unit = {},
    /** Your salary as a line under the income total (spec 4.7). */
    showIncomeLines: Boolean = true,
    /** Cards from other features, drawn with Home's options (spec 11.2). */
    otherCards: Map<HomeCard, @Composable (HomeOptions) -> Unit> = emptyMap(),
) {
    val layout by viewModel.homeLayout.collectAsStateWithLifecycle()
    val grey = MaterialTheme.colorScheme.onSurfaceVariant

    Column(Modifier.padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Spacer(Modifier.height(LocalTopBarSpace.current))
        val home = layout ?: return@Column
        val o = home.options
        val cards = home.visible()
        if (cards.isEmpty()) {
            AppCard {
                Column(Modifier.fillMaxWidth().padding(Spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Home is empty", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = onCustomize, modifier = Modifier.padding(top = Spacing.sm)) { Text("Customize Home") }
                }
            }
        }
        cards.forEach { card ->
            when (card) {
                HomeCard.TOTALS -> TotalsCard(viewModel, o, showIncomeLines)
                HomeCard.WHERE -> WhereCard(viewModel, o, onOpenWhereItWent)
                HomeCard.ACCOUNTS -> AccountsCard(viewModel, o, onOpenAccounts)
                HomeCard.LATEST -> LatestCard(viewModel, o, onOpenEntry, onSeeAll)
                else -> otherCards[card]?.invoke(o)
            }
        }
        if (cards.isNotEmpty()) {
            TextButton(onClick = onCustomize, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                AppIconView(AppIcon.Edit, null, modifier = Modifier.size(18.dp))
                Text("Customize Home", Modifier.padding(start = Spacing.sm), color = grey)
            }
        }
        BottomBarSpace()
    }
}

private fun periodWord(p: HomePeriod): String = when (p) {
    HomePeriod.MONTH -> "in " + YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM"))
    HomePeriod.WEEK -> "this week"
    HomePeriod.TODAY -> "today"
}

@Composable
private fun TotalsCard(viewModel: ListViewModel, o: HomeOptions, showIncomeLines: Boolean) {
    val data by viewModel.totalsEntries.collectAsStateWithLifecycle()
    val (entries, refunds) = data
    val summary = EntryList.summary(entries, refunds)
    val word = periodWord(o.totalsPeriod)
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        StatTile("Spent $word", Money.formatList(summary.spentPaise), AppTheme.money.expense, Modifier.weight(1f))
        StatTile("Earned $word", Money.formatList(summary.incomePaise), AppTheme.money.income, Modifier.weight(1f))
    }
    if (showIncomeLines && o.showSalary) {
        val salary = entries.filter { it.type == "INCOME" && it.categoryId == Income.SALARY_CATEGORY }.sumOf { it.amountPaise }
        if (salary > 0) {
            Text("Salary " + Money.formatList(salary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(start = Spacing.md), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun WhereCard(viewModel: ListViewModel, o: HomeOptions, onOpenWhereItWent: () -> Unit) {
    val data by viewModel.whereEntries.collectAsStateWithLifecycle()
    val summary = EntryList.summary(data.first, data.second, top = o.whereCount)
    if (summary.topCategories.isEmpty()) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionHeading(if (o.wherePeriod == HomePeriod.WEEK) "Where it went this week" else "Where it went", Modifier.weight(1f))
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

@Composable
private fun AccountsCard(viewModel: ListViewModel, o: HomeOptions, onOpenAccounts: () -> Unit) {
    val all by viewModel.accounts.collectAsStateWithLifecycle()
    val cardLines by viewModel.cardLines.collectAsStateWithLifecycle()
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    val accounts = o.accountsShown(all) { it.id }
    SectionHeading("Accounts")
    if (all.isEmpty()) {
        TextButton(onClick = onOpenAccounts) { Text("Add your accounts to see balances here") }
        return
    }
    if (accounts.isEmpty()) {
        TextButton(onClick = onOpenAccounts) { Text("Every account is hidden from Home") }
        return
    }
    AppCard(Modifier.clickable(onClick = onOpenAccounts)) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            accounts.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.name, style = MaterialTheme.typography.bodyLarge)
                        if (o.showCardLines) cardLines[a.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = grey) }
                    }
                    Text(
                        Money.formatList(a.balancePaise),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (a.balancePaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (o.showAccountsTotal) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(o.totalLabel(all) { it.id }, style = MaterialTheme.typography.titleSmall, color = grey, modifier = Modifier.weight(1f))
                    Text(Money.formatList(accounts.sumOf { it.balancePaise }), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun LatestCard(viewModel: ListViewModel, o: HomeOptions, onOpenEntry: (String) -> Unit, onSeeAll: () -> Unit) {
    val all by viewModel.recent.collectAsStateWithLifecycle()
    val recent = all.take(o.latestCount)
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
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
}
