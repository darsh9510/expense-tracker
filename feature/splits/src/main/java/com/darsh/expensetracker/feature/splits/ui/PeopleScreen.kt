package com.darsh.expensetracker.feature.splits.ui

import androidx.compose.ui.text.style.TextOverflow
import com.darsh.expensetracker.core.designsystem.EmptyState
import com.darsh.expensetracker.core.designsystem.IconBubble
import androidx.compose.material3.InputChip
import com.darsh.expensetracker.core.designsystem.LocalTopBarSpace
import com.darsh.expensetracker.core.designsystem.LocalBottomBarSpace
import com.darsh.expensetracker.core.designsystem.BottomBarSpace
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.splits.domain.People
import com.darsh.expensetracker.feature.splits.domain.PersonItem

/** The People tab: everyone with where you stand, open balances first (spec 3.1). */
@Composable
fun PeopleContent(
    viewModel: PeopleViewModel,
    onOpen: (String) -> Unit,
    onOpenEvents: () -> Unit = {},
    onAdd: () -> Unit = {},
    /** Your partner's row (spec 19.3), shown above Events when they share something. */
    top: @Composable () -> Unit = {},
) {
    val everyone by viewModel.people.collectAsStateWithLifecycle()
    var showArchived by rememberSaveable { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf<People.Filter?>(null) }
    val active = People.ordered(everyone)
    val archived = everyone.filter { it.isArchived }.sortedBy { it.name.lowercase() }
    // Copy on a person's row puts their "what's pending" message on the clipboard; the row then says so.
    @Suppress("DEPRECATION") val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var copied by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(copied) { if (copied != null) { kotlinx.coroutines.delay(2_500); copied = null } }

    if (everyone.isEmpty()) {
        Column(Modifier.fillMaxSize().padding(top = LocalTopBarSpace.current, bottom = LocalBottomBarSpace.current).padding(horizontal = Spacing.md)) {
            top()
            EventsLink(onOpenEvents)
            Column(Modifier.weight(1f)) { EmptyPeople(onAdd) }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.md, top = LocalTopBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        item(key = "partner") { top() }
        item(key = "events") { EventsLink(onOpenEvents) }
        peopleItems(
            active, archived, showArchived, filter,
            onFilter = { tapped -> filter = People.Filter.toggle(filter, tapped) },
            onToggleArchived = { showArchived = !showArchived },
            onOpen = onOpen,
            onCopy = { p -> scope.launch { clipboard.setText(androidx.compose.ui.text.AnnotatedString(viewModel.pendingText(p))); copied = p.id } },
            copied = copied,
        )
    }
}

/** People › Events (spec 3.5): a full-width card, named simply "Events" (Darsh, 10 Dec 2026). */
@Composable
private fun EventsLink(onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth().padding(bottom = Spacing.sm)) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.md, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            IconBubble(AppIcon.Calendar, MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) {
                Text("Events", style = MaterialTheme.typography.titleMedium)
                Text("Trips and outings you split", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyPeople(onAdd: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        EmptyState(AppIcon.NavPeople, "Nobody here yet. Add someone to split bills with or lend money to.",
            actionLabel = "Add person", onAction = onAdd)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.peopleItems(
    active: List<PersonItem>,
    archived: List<PersonItem>,
    showArchived: Boolean,
    filter: People.Filter?,
    onFilter: (People.Filter) -> Unit,
    onToggleArchived: () -> Unit,
    onOpen: (String) -> Unit,
    onCopy: (PersonItem) -> Unit = {},
    copied: String? = null,
) {
    item(key = "totals") {
        val (owedToYou, youOwe) = People.totals(active)
        // Inner padding keeps the totals off the card's edge (Darsh, 10 Dec 2026).
        AppCard(Modifier.fillMaxWidth().padding(bottom = Spacing.sm)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Total("Owed to you", owedToYou, AppTheme.money.income, filter == People.Filter.OWED_TO_YOU, Modifier.weight(1f)) { onFilter(People.Filter.OWED_TO_YOU) }
                Total("You owe", youOwe, AppTheme.money.expense, filter == People.Filter.YOU_OWE, Modifier.weight(1f)) { onFilter(People.Filter.YOU_OWE) }
            }
        }
    }
    if (filter != null) {
        item(key = "filter") {
            InputChip(
                selected = true,
                onClick = { onFilter(filter) },
                label = { Text(filter.label) },
                trailingIcon = { AppIconView(AppIcon.Close, "Show everyone", size = 16.dp) },
            )
        }
    }
    val shown = People.filtered(active, filter)
    items(shown, key = { it.id }) { p -> Box(Modifier.animateItem()) { PersonRow(p, onClick = { onOpen(p.id) }, onCopy = { onCopy(p) }, copied = copied == p.id) } }
    if (filter != null && shown.isEmpty()) {
        item(key = "none") {
            Text(
                if (filter == People.Filter.OWED_TO_YOU) "Nobody owes you anything right now." else "You don't owe anyone right now.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(Spacing.sm),
            )
        }
    }
    if (filter == null && archived.isNotEmpty()) {
        item(key = "archived") {
            TextButton(onClick = onToggleArchived) {
                Text(if (showArchived) "Hide archived (${archived.size})" else "Show archived (${archived.size})")
            }
        }
        if (showArchived) items(archived, key = { it.id }) { p -> PersonRow(p, onClick = { onOpen(p.id) }, dimmed = true) }
    }
    item { BottomBarSpace() }
}

@Composable
private fun Total(label: String, paise: Long, color: Color, chosen: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(MaterialTheme.shapes.medium)
            .background(if (chosen) color.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClickLabel = "Show only these people", onClick = onClick)
            .padding(Spacing.sm),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (chosen) color else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            Money.formatList(paise),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (paise == 0L) MaterialTheme.colorScheme.onSurface else color,
        )
    }
}

/** One person: a round initial, their name, and "Owes you ₹400" in green or "You owe ₹300" in red. */
@Composable
fun PersonRow(p: PersonItem, onClick: () -> Unit, dimmed: Boolean = false, onCopy: (() -> Unit)? = null, copied: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.sm, horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Initial(p.name)
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                p.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            p.phone?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text(
            if (copied) "Copied" else People.balanceText(p),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (p.balancePaise == 0L) FontWeight.Normal else FontWeight.SemiBold,
            color = when {
                p.balancePaise > 0 -> AppTheme.money.income
                p.balancePaise < 0 -> AppTheme.money.expense
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = if (copied) Modifier.testTag("person-copied-${p.id}") else Modifier,
        )
        // Copy the pending message without opening the person (only when something is pending).
        if (onCopy != null && p.balancePaise != 0L) {
            androidx.compose.material3.IconButton(onClick = onCopy, modifier = Modifier.testTag("person-copy-${p.id}")) {
                AppIconView(if (copied) AppIcon.Check else AppIcon.Copy, "Copy what's pending with ${p.name}", size = 20.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** The first letter of a name in a circle. */
@Composable
fun Initial(name: String, size: Int = 40) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "?",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
}
