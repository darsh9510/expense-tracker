package com.darsh.expensetracker.feature.splits.ui

import com.darsh.expensetracker.core.designsystem.EntryHold

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.testTag
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.splits.domain.HistoryItem
import com.darsh.expensetracker.feature.splits.domain.PersonHistory
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A button on the person screen, such as Settle up. Added by the features that need them (3.6, 3.8, 3.9). */
data class PersonAction(
    val label: String,
    val icon: AppIcon,
    /** Shown only for some people, such as Remind for someone who owes you (spec 3.9). */
    val showFor: (com.darsh.expensetracker.feature.splits.domain.PersonItem) -> Boolean = { true },
    val onClick: () -> Unit,
)

/**
 * One person (spec 3.7): where you stand at the top, then every split, loan and settle up, newest first,
 * with the balance after each. Tapping a line opens its entry.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonScreen(
    viewModel: PersonViewModel,
    personId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenEntry: (transactionId: String, entryType: String?) -> Unit,
    actions: List<PersonAction> = emptyList(),
    /** A note after a change, such as "Rahul paid ₹500 · Rahul now owes you ₹750". */
    notice: String? = null,
) {
    LaunchedEffect(personId) { viewModel.open(personId) }
    val person by viewModel.person.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    val chaseDay by viewModel.chaseDay.collectAsStateWithLifecycle()
    val p = person?.takeIf { it.id == personId }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(p?.name ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = { IconButton(onClick = onEdit) { AppIconView(AppIcon.Edit, "Edit person") } },
            )
        },
    ) { padding ->
        if (p == null) return@Scaffold
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            item(key = "top") {
                AppCard(Modifier.fillMaxWidth()) {
                  // Room inside the card on every side, so the picture and buttons don't touch its edge.
                  Column(Modifier.padding(Spacing.md)) {
                    // Tap the name to edit their details, the same as the pencil.
                    Row(Modifier.fillMaxWidth().clickable(onClick = onEdit), verticalAlignment = Alignment.CenterVertically) {
                        Initial(p.name, size = 48)
                        Column(Modifier.padding(start = Spacing.md)) {
                            Text(
                                PersonHistory.headline(p.name, p.balancePaise),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = when {
                                    p.balancePaise > 0 -> AppTheme.money.income
                                    p.balancePaise < 0 -> AppTheme.money.expense
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                            if (p.isArchived) {
                                Text("Archived", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    val shown = actions.filter { it.showFor(p) }
                    if (shown.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth().padding(top = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            shown.forEach { a ->
                                OutlinedButton(onClick = a.onClick, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = Spacing.xs)) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        AppIconView(a.icon, null, size = 18.dp)
                                        Text(a.label, maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                  }
                }
            }
            // Remind me to chase them, while they owe you (spec 14.4).
            if (p.balancePaise > 0 && !p.isArchived) {
                item(key = "chase") { ChaseCard(chaseDay, viewModel.today(), viewModel::setChase, viewModel::removeChase) }
            }
            notice?.let { n ->
                item(key = "notice") {
                    Text(n, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = Spacing.sm))
                }
            }
            // What's pending both ways, item by item (spec 18.6). All settled: nothing.
            pending?.takeIf { it.balancePaise != 0L && it.balancePaise == p.balancePaise }?.let { pend ->
                item(key = "pending") { PendingSection(p.name, pend, onOpenEntry) }
            }
            item(key = "heading") { SectionHeading("History") }
            if (history.isEmpty()) {
                item(key = "empty") {
                    Text(
                        "Nothing yet. Split a bill with ${p.name}, or record a loan, and it shows up here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(history, key = { it.line.id }) { h ->
                val id = h.line.transactionId
                if (id == null) HistoryRow(h, Modifier)
                else EntryHold(id, canAddAgain = h.line.entryType == "EXPENSE", onClick = { onOpenEntry(id, h.line.entryType) }) { taps ->
                    // Press and hold: Add again, Edit, Move to Trash (spec 12.7).
                    HistoryRow(h, taps)
                }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }
}

/**
 * What's pending both ways (spec 18.6), as a card: each side has a heading with its total, then one row per item with
 * the date, what it was and the amount still open. The overall sits at the bottom with Copy, which puts the whole
 * list on the clipboard as text to paste anywhere (Darsh, 23 Dec 2026).
 */
@Composable
private fun PendingSection(name: String, p: com.darsh.expensetracker.feature.splits.domain.Pending, onOpenEntry: (String, String?) -> Unit) {
    val list = com.darsh.expensetracker.feature.splits.domain.PendingList
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    @Suppress("DEPRECATION") val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var copied by remember(p) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("pending"), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeading("Pending")
        val onlyAhead = (p.theyOwe + p.youOwe).all { it.line == null }
        if (!onlyAhead) {
            listOf(true to p.theyOwe, false to p.youOwe).forEach { (theirs, items) ->
                if (items.isEmpty()) return@forEach
                val tint = if (theirs) AppTheme.money.income else AppTheme.money.expense
                AppCard(Modifier.fillMaxWidth().testTag(if (theirs) "pending-theirs" else "pending-yours")) {
                    Column(Modifier.padding(vertical = Spacing.sm)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (theirs) list.theyOweHeading(name) else list.youOweHeading(name), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text(Money.formatList(items.sumOf { it.leftPaise }), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = tint)
                        }
                        items.forEachIndexed { index, item ->
                            if (index > 0) androidx.compose.material3.HorizontalDivider(Modifier.padding(start = 72.dp, end = Spacing.md), color = MaterialTheme.colorScheme.outlineVariant)
                            PendingRow(item, theirs, tint, onOpenEntry)
                        }
                    }
                }
            }
        }
        // The overall in one line.
        list.overall(name, p)?.let {
            Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    it,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.md).testTag("pending-overall"),
                )
            }
        }
        // The message itself, exactly as Copy pastes it (Darsh, 23 Dec 2026: "not only just a copy button").
        AppCard(Modifier.fillMaxWidth().testTag("pending-message-card")) {
            Column(Modifier.padding(start = Spacing.md, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.md)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Message to send", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    androidx.compose.material3.TextButton(
                        onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(list.copyText(name, p))); copied = true },
                        modifier = Modifier.testTag("pending-copy"),
                    ) {
                        AppIconView(if (copied) AppIcon.Check else AppIcon.Copy, null, size = 18.dp, modifier = Modifier.padding(end = Spacing.xs))
                        Text(if (copied) "Copied" else "Copy")
                    }
                }
                Surface(
                    Modifier.fillMaxWidth().padding(end = Spacing.sm),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        list.copyText(name, p),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(Spacing.md).testTag("pending-message"),
                    )
                }
                if (copied) Text("Copied. Paste it anywhere.", style = MaterialTheme.typography.bodySmall, color = grey, modifier = Modifier.padding(top = Spacing.xs))
            }
        }
    }
}

/** One pending item: a date chip, what it was with its share and any part paid, and what's still open. */
@Composable
private fun PendingRow(item: com.darsh.expensetracker.feature.splits.domain.PendingItem, theirs: Boolean, tint: androidx.compose.ui.graphics.Color, onOpenEntry: (String, String?) -> Unit) {
    val list = com.darsh.expensetracker.feature.splits.domain.PendingList
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    val id = item.line?.transactionId
    Row(
        Modifier.fillMaxWidth()
            .then(if (id != null) Modifier.clickable(onClickLabel = "Open entry") { onOpenEntry(id, item.line?.entryType) } else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(Modifier.size(44.dp), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val day = list.itemDay(item)
                if (day != null) {
                    Text(day.first, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(day.second, style = MaterialTheme.typography.labelSmall, color = grey)
                } else {
                    AppIconView(AppIcon.Wallet, null, size = 20.dp, tint = grey)
                }
            }
        }
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(list.itemTitle(item), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            list.itemDetail(item, theirs)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = grey) }
        }
        Text(
            Money.formatList(item.leftPaise),
            Modifier.padding(start = Spacing.sm),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = tint,
        )
    }
}

@Composable
private fun HistoryRow(h: HistoryItem, taps: Modifier) {
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth()
            .then(taps)
            .padding(vertical = Spacing.sm, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(h.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val date = LocalDate.parse(h.line.date).format(DateTimeFormatter.ofPattern("d MMM yyyy"))
            Text(
                listOfNotNull(date, h.line.eventName).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = grey,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                PersonHistory.amountText(h.line.amountPaise),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (h.line.amountPaise >= 0) AppTheme.money.income else AppTheme.money.expense,
            )
            Text("Balance ${balanceText(h.runningPaise)}", style = MaterialTheme.typography.labelSmall, color = grey)
        }
    }
}

/** "₹400" when they owe you, "−₹300" when you owe them. */
private fun balanceText(paise: Long) = if (paise < 0) "−" + Money.formatList(-paise) else Money.formatList(paise)
