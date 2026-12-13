package com.darsh.expensetracker.feature.planning.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.HeroCard
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.designsystem.StatTile
import com.darsh.expensetracker.feature.planning.domain.AccountSafe
import com.darsh.expensetracker.feature.planning.domain.Planner
import com.darsh.expensetracker.feature.planning.domain.SafeToSpend
import java.time.format.DateTimeFormatter

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM")

/**
 * Safe to spend on Home (spec 6.3): the total stays on the card, so Home stays calm. Tap it for a bottom sheet with
 * each account's own amount and how the total is worked out (D-72). [showHint] shows the line that says so (spec 11.2).
 */
@Composable
fun SafeToSpendCard(
    viewModel: PlanViewModel,
    showHint: Boolean = true,
    /** "₹x a day for y days" (spec 11.2). */
    showPerDay: Boolean = true,
    /** The "Cash, bank and UPI" and "Cards and bills" tiles (spec 11.2). */
    showTiles: Boolean = true,
    /** False while Home is being edited, so a tap doesn't open the sheet (spec 11.2). */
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
            Text("Tap for each account", style = MaterialTheme.typography.labelMedium, color = look.heroAccent,
                modifier = Modifier.padding(top = Spacing.md))
        }
    }
    if (open) SafeToSpendSheet(s, onClose = { open = false })
}

/**
 * The Safe to spend sheet (D-72), opened from Home and from the Entries tile. Two views on one switch:
 * **By account** (the default): one quiet row per cash, bank and UPI account, its own amount, never added up;
 * **How it's worked out**: the lines of the total. Long lists scroll inside the sheet, so the page behind stays as it is.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeToSpendSheet(s: SafeToSpend, onClose: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(0) }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = Spacing.md).navigationBarsPadding().testTag("safe-sheet")) {
            Text("Safe to spend", style = MaterialTheme.typography.titleLarge)
            Text(
                "This month, from the money you have now",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = Spacing.md)) {
                listOf("By account", "How it's worked out").forEachIndexed { i, label ->
                    SegmentedButton(
                        selected = tab == i,
                        onClick = { tab = i },
                        shape = SegmentedButtonDefaults.itemShape(i, 2),
                        modifier = Modifier.testTag(if (i == 0) "safe-by-account" else "safe-worked-out"),
                    ) { Text(label, maxLines = 1) }
                }
            }
            if (tab == 0) AccountRows(s) else WorkedOut(s)
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun AccountRows(s: SafeToSpend) {
    if (s.accounts.isEmpty()) {
        Text("No cash, bank or UPI accounts yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    LazyColumn(Modifier.heightIn(max = 420.dp).testTag("safe-accounts")) {
        items(s.accounts, key = { it.id }) { a ->
            AccountRow(a)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        }
    }
    if (s.sharedPaise < 0) {
        Text(
            Money.formatList(-s.sharedPaise) + " more is due that isn't tied to one account: card dues, goal plans and bills paid by card.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.sm),
        )
    }
}

@Composable
private fun AccountRow(a: AccountSafe) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a.billsPaise > 0) {
                Text(
                    Money.formatList(a.billsPaise) + " of bills still due",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            if (a.totalPaise < 0) "Over by " + Money.formatList(-a.totalPaise) else Money.formatList(a.totalPaise),
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            color = if (a.totalPaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun WorkedOut(s: SafeToSpend) {
    LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        item { Line("Cash, bank and UPI", s.moneyPaise, minus = false) }
        item { Line("Owed on cards", s.cardOwedPaise, minus = true) }
        if (s.bills.isEmpty()) item { Line("Bills still to come this month", 0, minus = true) }
        items(s.bills.size) { i -> val b = s.bills[i]; Line(b.name + " · " + b.date.format(DAY_MONTH), b.amountPaise, minus = true) }
        item { Line("Goal plans not yet set aside", s.goalsPaise, minus = true) }
        item { HorizontalDivider() }
        item {
            Row {
                Text("Safe to spend", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(Money.formatList(s.totalPaise), fontWeight = FontWeight.SemiBold, color = if (s.totalPaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface)
            }
        }
        item {
            Text(
                "Only accounts that count in net worth are used. Salary still to come isn't added: this is what you can spend from the money you have now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Line(label: String, paise: Long, minus: Boolean) {
    Row {
        Text(label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text((if (minus && paise != 0L) "− " else "") + Money.formatList(paise))
    }
}
