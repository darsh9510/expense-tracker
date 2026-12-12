package com.darsh.expensetracker.feature.transactions.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import com.darsh.expensetracker.core.designsystem.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.OpeningDateNote
import com.darsh.expensetracker.core.designsystem.rememberSteadyText
import com.darsh.expensetracker.core.designsystem.KeyboardSpace
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.Frequency
import com.darsh.expensetracker.feature.transactions.domain.Recurring
import com.darsh.expensetracker.feature.transactions.domain.RecurringMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Settings › Recurring: every rule, with pause and its next date (spec 2.7). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScreen(viewModel: RecurringViewModel, onBack: () -> Unit, onEdit: (String) -> Unit) {
    val rules by viewModel.rules.collectAsStateWithLifecycle()
    // Collected so the summaries have names to show.
    viewModel.categories.collectAsStateWithLifecycle()
    viewModel.accountNames.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Recurring") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        val list = rules ?: return@Scaffold
        if (list.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(Spacing.lg), contentAlignment = Alignment.Center) {
                Text(
                    "No recurring entries yet. Open any entry, or start a new one, and tap \"Make recurring\".",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            items(list, key = { it.id }) { r ->
                AppCard(modifier = Modifier.clickable { onEdit(r.id) }) {
                    Row(Modifier.fillMaxWidth().padding(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(Recurring.title(r), style = MaterialTheme.typography.titleMedium)
                            Text(Recurring.describe(r), style = MaterialTheme.typography.bodyMedium)
                            val next = Recurring.upcoming(r)
                            Text(
                                when {
                                    r.isPaused -> "Paused"
                                    next == null -> "Ended"
                                    else -> "Next: " + next.format(DAY) + if (r.mode == RecurringMode.REMIND) " · Reminds you" else ""
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (r.isPaused || next == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                            )
                        }
                        Switch(checked = !r.isPaused, onCheckedChange = { on -> viewModel.setPaused(r.id, !on) })
                    }
                }
            }
        }
    }
}

/** Making or changing a rule: when it repeats, until when, and whether it adds or reminds (spec 2.7). */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecurringEditScreen(viewModel: RecurringViewModel, onDone: () -> Unit) {
    val editing by viewModel.editing.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    viewModel.categories.collectAsStateWithLifecycle()
    viewModel.accountNames.collectAsStateWithLifecycle()
    var picking by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Android 13 and later ask before an app may show notifications: asked when "Remind me" is picked.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (editing?.id.isNullOrEmpty()) "Make recurring" else "Recurring entry") },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Close, "Close") } },
                actions = {
                    if (!editing?.id.isNullOrEmpty()) IconButton(onClick = { confirmDelete = true }) { AppIconView(AppIcon.Delete, "Delete rule") }
                },
            )
        },
    ) { padding ->
        val rule = editing ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(value = rule.name, onValueChange = { v -> viewModel.update { it.copy(name = v) } }, label = "Name")
            Text(viewModel.summary(rule.draft), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SectionHeading("Repeat")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Frequency.entries.forEach { f ->
                    FilterChip(selected = rule.frequency == f, onClick = { viewModel.update { it.copy(frequency = f) } }, label = { Text(f.label) })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Every", style = MaterialTheme.typography.bodyLarge)
                // Keeps its own typed text so the keyboard stays steady (issue 87).
                val (every, setEvery) = rememberSteadyText(rule.interval.toString()) { v ->
                    v.filter(Char::isDigit).take(2).toIntOrNull()?.let { n -> viewModel.update { it.copy(interval = n) } }
                }
                OutlinedTextField(
                    value = every,
                    onValueChange = setEvery,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.width(72.dp).padding(horizontal = Spacing.sm),
                )
                Text(rule.frequency.unit + if (rule.interval == 1) "" else "s", style = MaterialTheme.typography.bodyLarge)
            }
            when (rule.frequency) {
                Frequency.WEEKLY -> FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    DayOfWeek.entries.forEach { d ->
                        FilterChip(
                            selected = d in rule.weekDays,
                            onClick = { viewModel.update { r -> r.copy(weekDays = if (d in r.weekDays) r.weekDays - d else r.weekDays + d) } },
                            label = { Text(SHORT_DAYS[d.value - 1]) },
                        )
                    }
                }
                Frequency.MONTHLY -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("On date", style = MaterialTheme.typography.bodyLarge)
                    val (day, setDay) = rememberSteadyText(rule.dayOfMonth?.toString().orEmpty()) { v ->
                        viewModel.update { it.copy(dayOfMonth = v.filter(Char::isDigit).take(2).toIntOrNull()) }
                    }
                    OutlinedTextField(
                        value = day,
                        onValueChange = setDay,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(72.dp).padding(horizontal = Spacing.sm),
                    )
                    Text("of the month", style = MaterialTheme.typography.bodyLarge)
                }
                else -> Unit
            }
            Text(Recurring.describe(rule), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)

            SectionHeading("Dates")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedButton(onClick = { picking = "start" }, modifier = Modifier.weight(1f)) {
                    Text("From " + LocalDate.parse(rule.startDate).format(DAY), maxLines = 1)
                }
                OutlinedButton(onClick = { picking = "end" }, modifier = Modifier.weight(1f)) {
                    Text(rule.endDate?.let { "Until " + LocalDate.parse(it).format(DAY) } ?: "Forever", maxLines = 1)
                }
            }
            val clash by viewModel.openingClash.collectAsStateWithLifecycle()
            clash?.let { c -> OpeningDateNote(c, onUse = viewModel::useOpeningDate, onCountFrom = { viewModel.countFromEntryDate() }) }

            SectionHeading("When it's due")
            RecurringMode.entries.forEach { m ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = rule.mode == m, onClick = {
                        viewModel.update { it.copy(mode = m) }
                        if (m == RecurringMode.REMIND && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = rule.mode == m, onClick = null)
                    Column(Modifier.padding(start = Spacing.sm)) {
                        Text(m.label, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (m == RecurringMode.AUTO) "The entry is added by itself, even if the app isn't opened."
                            else "A notification opens the entry filled in, for you to check and save.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton(text = "Save", onClick = { viewModel.save(onDone) }, modifier = Modifier.fillMaxWidth())
            if (rule.id.isEmpty()) {
                Text(
                    "Changing one entry later never changes the rule.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            KeyboardSpace()
        }
    }

    picking?.let { which ->
        val rule = editing ?: return@let
        val current = if (which == "start") rule.startDate else rule.endDate ?: rule.startDate
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(current).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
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
            dismissButton = {
                if (which == "end") {
                    TextButton(onClick = { viewModel.update { it.copy(endDate = null) }; picking = null }) { Text("Forever") }
                } else {
                    TextButton(onClick = { picking = null }) { Text("Cancel") }
                }
            },
        ) { DatePicker(state = state) }
    }

    if (confirmDelete) {
        val id = editing?.id.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this rule?") },
            text = { Text("No more entries will be added. Entries it already added stay.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.delete(id, onDone) }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
private val SHORT_DAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
