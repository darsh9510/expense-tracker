package com.darsh.expensetracker.feature.splits.ui

import com.darsh.expensetracker.core.designsystem.EmptyState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.splits.domain.EventItem
import com.darsh.expensetracker.feature.splits.domain.Events
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")

/** "10 Dec 2026 to 14 Dec 2026", "From 10 Dec 2026" or null. */
private fun datesText(e: EventItem): String? = when {
    e.startDate != null && e.endDate != null && e.endDate != e.startDate ->
        "${LocalDate.parse(e.startDate).format(DAY)} to ${LocalDate.parse(e.endDate).format(DAY)}"
    e.startDate != null -> LocalDate.parse(e.startDate).format(DAY)
    else -> null
}

/** People › Events: active events first, finished ones after, archived ones folded away (spec 3.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventsScreen(viewModel: EventsViewModel, onBack: () -> Unit, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    val events by viewModel.events.collectAsStateWithLifecycle()
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val today = LocalDate.now().toString()
    val shown = Events.ordered(events, today)
    val archived = events.filter { it.isArchived }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Events") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
        floatingActionButton = { FloatingActionButton(onClick = onAdd) { AppIconView(AppIcon.Add, "Add event") } },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(Spacing.md)) {
            if (events.isEmpty()) {
                item {
                    EmptyState(AppIcon.Calendar, "No events yet. Group split bills under an event, such as a Goa trip, to see what it cost and who owes whom.",
                        actionLabel = "Add event", onAction = onAdd)
                }
            }
            items(shown, key = { it.id }) { e -> EventRow(e, active = Events.isActive(e, today), onClick = { onOpen(e.id) }) }
            if (archived.isNotEmpty()) {
                item(key = "archived") {
                    TextButton(onClick = { showArchived = !showArchived }) {
                        Text(if (showArchived) "Hide archived (${archived.size})" else "Show archived (${archived.size})")
                    }
                }
                if (showArchived) items(archived, key = { it.id }) { e -> EventRow(e, active = false, onClick = { onOpen(e.id) }) }
            }
            item { Spacer(Modifier.size(80.dp)) }
        }
    }
}

@Composable
private fun EventRow(e: EventItem, active: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = Spacing.sm, horizontal = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIconView(AppIcon.Calendar, null, tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(start = Spacing.md)) {
            Text(e.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = listOfNotNull(datesText(e), if (e.isArchived) "Archived" else if (!active) "Finished" else null).joinToString(" · ")
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * One event (spec 3.5): what it cost, your share, each person's share and balance for it
 * ("Rahul owes you ₹1,250 for Goa trip") with a Settle button, then its bills.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventScreen(
    viewModel: EventsViewModel,
    eventId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onSettle: (personId: String) -> Unit,
    onOpenBill: (String) -> Unit,
    /** WhatsApp reminder for this event only (spec 3.9). */
    onRemind: (personId: String) -> Unit = {},
    /** A new split bill already in this event (D-34). */
    onAddBill: () -> Unit = {},
    /** The whole event as one message for the group (spec 14.5). */
    onShare: () -> Unit = {},
) {
    LaunchedEffect(eventId) { viewModel.open(eventId) }
    val events by viewModel.events.collectAsStateWithLifecycle()
    val summary by viewModel.summary.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val event = events.firstOrNull { it.id == eventId }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(event?.name ?: "") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = { IconButton(onClick = onEdit) { AppIconView(AppIcon.Edit, "Edit event") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddBill,
                icon = { AppIconView(AppIcon.Add, null) },
                text = { Text("Add bill") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
    ) { padding ->
        val e = event ?: return@Scaffold
        val s = summary
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            item(key = "totals") {
                AppCard(Modifier.fillMaxWidth()) {
                  Column(Modifier.padding(Spacing.md)) {
                    datesText(e)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    Row(Modifier.fillMaxWidth().padding(top = Spacing.xs)) {
                        Column(Modifier.weight(1f)) {
                            Text("Total cost", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Money.formatList(s?.totalPaise ?: 0), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Your share", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(Money.formatList(s?.mySharePaise ?: 0), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    // One message for the group with every bill, share and who owes whom (spec 14.5).
                    androidx.compose.material3.OutlinedButton(
                        onClick = onShare,
                        enabled = bills.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.sm).testTag("event-share"),
                    ) {
                        AppIconView(AppIcon.Share, null, size = 18.dp)
                        Text("Share summary", modifier = Modifier.padding(start = Spacing.xs))
                    }
                    if (bills.isEmpty()) {
                        Text("Add a bill first", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
            }
            if (!s?.people.isNullOrEmpty()) item(key = "people-h") { SectionHeading("People") }
            items(s?.people.orEmpty(), key = { "p-" + it.personId }) { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Initial(p.name)
                    Column(Modifier.weight(1f).padding(start = Spacing.md)) {
                        Text(Events.balanceText(p.name, p.balancePaise, e.name), style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                p.balancePaise > 0 -> AppTheme.money.income
                                p.balancePaise < 0 -> AppTheme.money.expense
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            })
                        Text("Share ${Money.formatList(p.sharePaise)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (p.balancePaise > 0L) TextButton(onClick = { onRemind(p.personId) }) { Text("Remind") }
                    if (p.balancePaise != 0L) TextButton(onClick = { onSettle(p.personId) }) { Text("Settle") }
                }
            }
            item(key = "bills-h") { SectionHeading("Bills") }
            if (bills.isEmpty()) {
                item(key = "no-bills") {
                    Text("No bills yet. Tap Add bill to add the first one.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(bills, key = { "b-" + it.id }) { b ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenBill(b.id) }.padding(vertical = Spacing.sm, horizontal = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(b.note ?: b.categoryName ?: "Shared bill", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(LocalDate.parse(b.date).format(DAY), b.paidByName?.let { "Paid by $it" }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Money.formatList(b.mySharePaise), fontWeight = FontWeight.SemiBold)
                        Text("of ${Money.formatList(b.amountPaise)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(Modifier.size(96.dp)) }
        }
    }
}

/** Add or edit an event: a name and optional dates (spec 3.5). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventEditScreen(viewModel: EventsViewModel, eventId: String?, onDone: (String?) -> Unit, onDeleted: () -> Unit = { onDone(null) }) {
    LaunchedEffect(eventId) { if (eventId == null) viewModel.startNew() else viewModel.startEdit(eventId) }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val saved = events.firstOrNull { it.id == eventId }
    var picking by remember { mutableStateOf<String?>(null) }
    /** The delete question is open, with the event's entry count. */
    var deleting by remember { mutableStateOf<Int?>(null) }
    var alsoEntries by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (eventId == null) "New event" else "Edit event") },
                navigationIcon = { IconButton(onClick = { onDone(eventId) }) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(value = form.name, onValueChange = { v -> viewModel.update { it.copy(name = v) } }, label = "Name, such as Goa trip")
            SectionHeading("Dates (optional)")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = { picking = "start" }, modifier = Modifier.weight(1f)) {
                    Text(form.startDate?.let { "From " + LocalDate.parse(it).format(DAY) } ?: "Start date")
                }
                OutlinedButton(onClick = { picking = "end" }, modifier = Modifier.weight(1f)) {
                    Text(form.endDate?.let { "To " + LocalDate.parse(it).format(DAY) } ?: "End date")
                }
            }
            if (form.startDate != null || form.endDate != null) {
                TextButton(onClick = { viewModel.update { it.copy(startDate = null, endDate = null) } }) { Text("Clear dates") }
            }
            Text(
                "A new split during these dates suggests this event.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppTextField(value = form.note, onValueChange = { v -> viewModel.update { it.copy(note = v) } }, label = "Note (optional)", singleLine = false)
            message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            PrimaryButton(text = "Save", onClick = { viewModel.save { id -> onDone(id) } }, modifier = Modifier.fillMaxWidth())
            if (saved != null) {
                OutlinedButton(onClick = { viewModel.setArchived(saved.id, !saved.isArchived); onDone(saved.id) }, modifier = Modifier.fillMaxWidth()) {
                    AppIconView(if (saved.isArchived) AppIcon.Unarchive else AppIcon.Archive, null)
                    Text(if (saved.isArchived) "  Restore from archive" else "  Archive")
                }
                Text(
                    "Archived events are hidden when you pick one. Their bills and balances stay.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = { viewModel.entryCount(saved.id) { n -> alsoEntries = false; deleting = n } },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppIconView(AppIcon.Delete, null, tint = MaterialTheme.colorScheme.error)
                    Text("  Delete event", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    val count = deleting
    if (count != null && saved != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${saved.name}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (count == 0) {
                        Text("It has no entries.")
                    } else {
                        Row(
                            Modifier.fillMaxWidth().clickable { alsoEntries = !alsoEntries },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.Checkbox(checked = alsoEntries, onCheckedChange = { alsoEntries = it })
                            Text(if (count == 1) "Also delete its 1 entry" else "Also delete its $count entries")
                        }
                        Text(
                            if (alsoEntries) "They go to Trash, where you can bring them back." else "Its entries stay, just without the event.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { deleting = null; viewModel.delete(saved.id, alsoEntries && count > 0, onDeleted) }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }

    picking?.let { which ->
        val current = if (which == "start") form.startDate else form.endDate ?: form.startDate
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (current?.let(LocalDate::parse) ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = null },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        viewModel.update { if (which == "start") it.copy(startDate = day) else it.copy(endDate = day) }
                    }
                    picking = null
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}

/** Pick the event a split, loan or settle up belongs to, or none (spec 3.5). Archived events aren't offered. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventPicker(events: List<EventItem>, selected: String?, onPick: (String?) -> Unit) {
    val today = LocalDate.now().toString()
    val offered = Events.ordered(events, today) + events.filter { it.id == selected && it.isArchived }
    if (offered.isEmpty()) return
    SectionHeading("Event")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        FilterChip(selected = selected == null, onClick = { onPick(null) }, label = { Text("None") })
        offered.forEach { e -> FilterChip(selected = selected == e.id, onClick = { onPick(e.id) }, label = { Text(e.name) }) }
    }
}
