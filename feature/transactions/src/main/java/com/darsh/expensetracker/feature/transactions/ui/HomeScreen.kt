package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.feature.transactions.domain.Income
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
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
 * Home (spec 2.13): this month's spending and income, the top 3 categories,
 * account balances and the last 5 entries. Meant to sit inside a scrolling column.
 */
@Composable
fun HomeContent(
    viewModel: ListViewModel,
    onOpenAccounts: () -> Unit,
    onOpenEntry: (String) -> Unit,
    onSeeAll: () -> Unit,
    /** Salary and allowance as two lines under the income total (spec 4.8). Off until v0.4 is released. */
    showIncomeLines: Boolean = true,
) {
    val thisMonth by viewModel.thisMonth.collectAsStateWithLifecycle()
    val thisMonthRefunds by viewModel.thisMonthRefunds.collectAsStateWithLifecycle()
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val cardLines by viewModel.cardLines.collectAsStateWithLifecycle()
    val summary = EntryList.summary(thisMonth, thisMonthRefunds)

    Column(Modifier.padding(horizontal = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        AppCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(Spacing.md)) {
                Text(YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM")), style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
                    Total("Spent", Money.formatList(summary.spentPaise), AppTheme.money.expense, Modifier.weight(1f))
                    Total("Income", Money.formatList(summary.incomePaise), AppTheme.money.income, Modifier.weight(1f))
                }
                if (showIncomeLines) {
                    val incomeRows = thisMonth.filter { it.type == "INCOME" }
                    val salary = incomeRows.filter { it.categoryId == Income.SALARY_CATEGORY }.sumOf { it.amountPaise }
                    val allowance = incomeRows.filter { it.categoryId == Income.ALLOWANCE_CATEGORY }.sumOf { it.amountPaise }
                    if (salary > 0 || allowance > 0) {
                        Row(Modifier.fillMaxWidth()) {
                            Spacer(Modifier.weight(1f))
                            Column(Modifier.weight(1f)) {
                                Text("Salary " + Money.formatList(salary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Allowance " + Money.formatList(allowance), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                if (summary.topCategories.isNotEmpty()) {
                    Text("Top spending", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xs))
                    summary.topCategories.forEach { c ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(28.dp).clip(CircleShape).background(hexColor(c.color ?: "#455A64")), contentAlignment = Alignment.Center) {
                                AppIconView(categoryIcon(c.icon ?: "Category"), null, size = 16.dp, tint = Color.White)
                            }
                            Spacer(Modifier.width(Spacing.sm))
                            Text(c.name, modifier = Modifier.weight(1f))
                            Text(Money.formatList(c.paise), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        SectionHeading("Accounts")
        if (accounts.isEmpty()) {
            TextButton(onClick = onOpenAccounts) { Text("Add your accounts to see balances here") }
        } else {
            AppCard(Modifier.fillMaxWidth().clickable(onClick = onOpenAccounts)) {
                Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    accounts.forEach { a ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(a.name)
                                cardLines[a.id]?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(
                                Money.formatList(a.balancePaise),
                                color = if (a.balancePaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Row(Modifier.padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        Text("Total", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text(Money.formatList(accounts.sumOf { it.balancePaise }), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionHeading("Latest", modifier = Modifier.weight(1f))
            if (recent.isNotEmpty()) TextButton(onClick = onSeeAll) { Text("See all") }
        }
        if (recent.isEmpty()) {
            Text("No entries yet. Tap + to add one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            recent.forEach { e -> EntryRowView(e, onClick = { onOpenEntry(e.id) }) }
        }
        Spacer(Modifier.size(80.dp))
    }
}
