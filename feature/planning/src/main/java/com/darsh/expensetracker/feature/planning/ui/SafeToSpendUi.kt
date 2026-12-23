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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.ui.semantics.Role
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
import com.darsh.expensetracker.feature.planning.domain.ChosenSafe
import com.darsh.expensetracker.feature.planning.domain.SafeChoice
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
    val picked by viewModel.safePicked.collectAsStateWithLifecycle()
    // A grey block the size of the card while it loads (spec 17.5).
    val s = value ?: run { com.darsh.expensetracker.core.designsystem.LoadingCard(180.dp); return }
    var open by remember { mutableStateOf(false) }
    val look = AppTheme.look
    // All accounts, or only the ones picked in the sheet (spec 15.1).
    val c = SafeChoice.chosen(s, picked)
    HeroCard(onClick = { if (canOpen()) open = true }) {
        val over = c.totalPaise < 0
        Text(
            (if (over) "Over this month by" else "Safe to spend this month") + (SafeChoice.names(c)?.let { " · $it" } ?: ""),
            style = MaterialTheme.typography.labelLarge, color = look.onHeroSoft, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("safe-label"),
        )
        Text(
            Money.formatList(com.darsh.expensetracker.core.designsystem.rememberCountUp(if (over) -c.totalPaise else c.totalPaise)),
            style = MaterialTheme.typography.displaySmall,
            color = if (over) look.heroSpend else look.onHero,
            modifier = Modifier.padding(top = Spacing.xs),
        )
        if (showPerDay) perDayText(c)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = look.onHeroSoft, modifier = Modifier.padding(top = Spacing.xs))
        }
        if (showTiles) Row(Modifier.padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            StatTile("Cash, bank and UPI", Money.formatList(c.moneyPaise), look.onHero, Modifier.weight(1f), onDark = true)
            StatTile(if (c.all) "Cards and bills" else "Bills", Money.formatList(c.cardsAndBillsPaise), look.onHero, Modifier.weight(1f), onDark = true)
        }
        if (showHint) {
            Text("Tap to see or choose accounts", style = MaterialTheme.typography.labelMedium, color = look.heroAccent,
                modifier = Modifier.padding(top = Spacing.md))
        }
    }
    if (open) SafeToSpendSheet(s, picked, onPick = viewModel::pickSafeAccount, onClose = { open = false })
}

private fun perDayText(c: ChosenSafe): String? = c.perDayPaise?.let {
    Money.formatList(it) + " a day for " + c.daysLeft + if (c.daysLeft == 1) " day" else " days"
}

/**
 * The Safe to spend sheet (D-72), opened from Home and from the Entries tile. Two views on one switch:
 * **By account** (the default): All accounts, then one row per cash, bank and UPI account with its own amount and a
 * tick box to count only the ones you choose (spec 15.1); **How it's worked out**: the lines of the figure shown.
 * Long lists scroll inside the sheet, so the page behind stays as it is. [onPick] with null means All accounts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafeToSpendSheet(s: SafeToSpend, picked: Set<String>, onPick: (String?) -> Unit, onClose: () -> Unit) {
    val c = SafeChoice.chosen(s, picked)
    val ticked = SafeChoice.inForce(s, picked)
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
            if (tab == 0) AccountRows(s, ticked, onPick) else if (c.all) WorkedOut(s) else WorkedOutChosen(c)
            Spacer(Modifier.height(Spacing.lg))
        }
    }
}

@Composable
private fun AccountRows(s: SafeToSpend, ticked: Set<String>, onPick: (String?) -> Unit) {
    if (s.accounts.isEmpty()) {
        Text("No cash, bank or UPI accounts yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    LazyColumn(Modifier.heightIn(max = 420.dp).testTag("safe-accounts")) {
        item(key = "all") {
            // All accounts: every account combined, card dues and goal plans taken off (spec 15.1).
            TickRow(ticked.isEmpty(), onTick = { onPick(null) }, tag = "safe-all") {
                Column(Modifier.weight(1f)) {
                    Text("All accounts", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("Combined, less card dues and goal plans", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Amount(s.totalPaise)
            }
            HorizontalDivider(color = divider)
        }
        items(s.accounts, key = { it.id }) { a ->
            TickRow(a.id in ticked, onTick = { onPick(a.id) }, tag = "safe-pick-${a.id}") { AccountCells(a) }
            HorizontalDivider(color = divider)
        }
    }
    Text(
        if (ticked.isEmpty()) "Tick accounts to count only those."
        else "Card dues, goal plans and bills not tied to one account count only in All accounts.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = Spacing.sm),
    )
}

/** A whole row that ticks, so the tap target is big and named (the box itself takes no taps). */
@Composable
private fun TickRow(on: Boolean, onTick: () -> Unit, tag: String, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onTick() })
            .padding(vertical = Spacing.sm).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = on, onCheckedChange = null, modifier = Modifier.padding(end = Spacing.md))
        content()
    }
}

@Composable
private fun Amount(paise: Long) {
    Text(
        if (paise < 0) "Over by " + Money.formatList(-paise) else Money.formatList(paise),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        color = if (paise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface,
    )
}

/** With some accounts chosen: each one's money less its bills, then the figure shown (spec 15.1). */
@Composable
private fun WorkedOutChosen(c: ChosenSafe) {
    LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        items(c.accounts, key = { it.id }) { a ->
            Column {
                Line(a.name, a.balancePaise, minus = false)
                if (a.billsPaise > 0) Line("Bills due from ${a.name}", a.billsPaise, minus = true)
            }
        }
        item { HorizontalDivider() }
        item {
            Row {
                Text("Safe to spend", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text(Money.formatList(c.totalPaise), fontWeight = FontWeight.SemiBold, color = if (c.totalPaise < 0) AppTheme.money.expense else MaterialTheme.colorScheme.onSurface)
            }
        }
        item {
            Text(
                "Only the accounts you ticked. Card dues and goal plans count only in All accounts.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.AccountCells(a: AccountSafe) {
        Column(Modifier.weight(1f)) {
            Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (a.billsPaise > 0) {
                Text(
                    Money.formatList(a.billsPaise) + " of bills still due",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Amount(a.totalPaise)
}

@Composable
private fun WorkedOut(s: SafeToSpend) {
    LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        item { Line("Cash, bank and UPI", s.moneyPaise, minus = false) }
        item { Line("Owed on cards", s.cardOwedPaise, minus = true) }
        if (s.bills.isEmpty()) item { Line("Bills still to come this month", 0, minus = true) }
        items(s.bills.size) { i -> val b = s.bills[i]; Line(b.name + " · " + b.date.format(DAY_MONTH), b.amountPaise, minus = true) }
        item { Line("Goal plans not yet set aside", s.goalsPaise, minus = true) }
        if (s.yearlyPaise > 0) item { Line("Put aside for yearly costs", s.yearlyPaise, minus = true) }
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
