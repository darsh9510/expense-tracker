package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.HeroCard
import com.darsh.expensetracker.core.designsystem.StatTile
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.planning.domain.Planner
import com.darsh.expensetracker.feature.planning.domain.SafeToSpend
import java.time.format.DateTimeFormatter

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM")

/** Safe to spend on Home (spec 6.3). Tap it to see each line of the sum. [showHint] shows the line that says so (spec 11.2). */
@Composable
fun SafeToSpendCard(
    viewModel: PlanViewModel,
    showHint: Boolean = true,
    /** "₹x a day for y days" (spec 11.2). */
    showPerDay: Boolean = true,
    /** The "Cash, bank and UPI" and "Cards and bills" tiles (spec 11.2). */
    showTiles: Boolean = true,
    /** False while Home is being edited, so a tap doesn't open the sum (spec 11.2). */
    canOpen: () -> Boolean = { true },
) {
    val value by viewModel.safeToSpend.collectAsStateWithLifecycle()
    val s = value ?: return
    var open by remember { mutableStateOf(false) }
    val look = AppTheme.look
    HeroCard(onClick = { if (canOpen()) open = true }) {
        val over = s.totalPaise < 0
        Text(if (over) "Over this month by" else "Safe to spend this month", style = MaterialTheme.typography.labelLarge, color = look.onHeroSoft)
        Text(
            Money.formatList(if (over) -s.totalPaise else s.totalPaise),
            style = MaterialTheme.typography.displaySmall,
            color = if (s.totalPaise < 0) look.heroSpend else look.onHero,
            modifier = Modifier.padding(top = Spacing.xs),
        )
        if (showPerDay) Planner.perDayText(s)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = look.onHeroSoft, modifier = Modifier.padding(top = Spacing.xs))
        }
        if (showTiles) Row(Modifier.padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatTile("Cash, bank and UPI", Money.formatList(s.moneyPaise), look.onHero, Modifier.weight(1f), onDark = true)
            StatTile("Cards and bills", Money.formatList(s.cardOwedPaise + s.billsPaise), look.onHero, Modifier.weight(1f), onDark = true)
        }
        if (showHint) {
            Text("Tap to see how it's worked out", style = MaterialTheme.typography.labelMedium, color = look.heroAccent,
                modifier = Modifier.padding(top = Spacing.md))
        }
    }
    if (open) SafeToSpendBreakdown(s, onClose = { open = false })
}

@Composable
private fun SafeToSpendBreakdown(s: SafeToSpend, onClose: () -> Unit) {
    // Total, or each account on its own (Darsh, 13 Dec 2026, D-70).
    var byAccount by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("How it's worked out") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    FilterChip(selected = !byAccount, onClick = { byAccount = false }, label = { Text("Total") }, modifier = Modifier.testTag("safe-total"))
                    FilterChip(selected = byAccount, onClick = { byAccount = true }, label = { Text("Each account") }, modifier = Modifier.testTag("safe-each-account"))
                }
                if (byAccount) {
                    s.accounts.forEach { a ->
                        Column {
                            Row {
                                Text(a.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(Money.formatList(a.totalPaise), color = if (a.totalPaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface)
                            }
                            if (a.billsPaise > 0) {
                                Text(
                                    Money.formatList(a.balancePaise) + " less " + Money.formatList(a.billsPaise) + " of bills to come",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (s.sharedPaise != 0L) {
                        Line("Cards, goals and other bills", -s.sharedPaise, minus = true)
                        Text(
                            "Owed on cards, goal plans, and bills with no account or paid by card aren't tied to one account, so they come off the total only.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Line("Cash, bank and UPI", s.moneyPaise, minus = false)
                    Line("Owed on cards", s.cardOwedPaise, minus = true)
                    if (s.bills.isEmpty()) Line("Bills still to come this month", 0, minus = true)
                    s.bills.forEach { b -> Line(b.name + " · " + b.date.format(DAY_MONTH), b.amountPaise, minus = true) }
                    Line("Goal plans not yet set aside", s.goalsPaise, minus = true)
                }
                HorizontalDivider()
                Row {
                    Text("Safe to spend", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(Money.formatList(s.totalPaise), fontWeight = FontWeight.SemiBold, color = if (s.totalPaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    "Only accounts that count in net worth are used. Salary still to come isn't added: this is what you can spend from the money you have now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("OK") } },
    )
}

@Composable
private fun Line(label: String, paise: Long, minus: Boolean) {
    Row {
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text((if (minus && paise != 0L) "− " else "") + Money.formatList(paise))
    }
}
