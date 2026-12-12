package com.darsh.expensetracker.feature.splits.ui

import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.OpeningDateNote
import com.darsh.expensetracker.core.designsystem.KeyboardSpace
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.splits.domain.DebtDirection
import com.darsh.expensetracker.feature.splits.domain.PersonHistory
import com.darsh.expensetracker.feature.splits.domain.Settle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Settle up with a person (spec 3.8): who paid whom, how much (all of it to start with), into or out of
 * which account, and when. Opened for a new payment ([personId]) or to change one ([settleId]).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettleScreen(
    viewModel: SettleViewModel,
    personId: String?,
    settleId: String?,
    onSaved: (String) -> Unit,
    onClose: () -> Unit,
    /** The caller already started the form (a new loan). */
    started: Boolean = false,
) {
    LaunchedEffect(personId, settleId) {
        if (started) return@LaunchedEffect
        if (settleId != null) viewModel.startEdit(settleId) else if (personId != null) viewModel.startNew(personId)
    }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val name by viewModel.name.collectAsStateWithLifecycle()
    val balance by viewModel.balance.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    // Spec 12.1: a tick when Save works, a double buzz when it can't, and a firmer one for Trash.
    val haptics = LocalHaptics.current
    LaunchedEffect(message) { if (message != null) haptics.perform(Feel.REJECT) }
    val savedFeel: (String) -> Unit = { msg -> haptics.perform(Feel.CONFIRM); onSaved(msg) }
    val warning by viewModel.warning.collectAsStateWithLifecycle()
    val clash by viewModel.openingClash.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    var pickingDate by remember { mutableStateOf(false) }
    var pickingPerson by remember { mutableStateOf(false) }
    val loan = form?.isLoan == true
    val who = name.ifEmpty { "them" }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        when {
                            !loan -> if (name.isEmpty()) "Settle up" else "Settle up with $name"
                            form?.direction == DebtDirection.OUT -> if (name.isEmpty()) "Lend money" else "Lend to $name"
                            else -> if (name.isEmpty()) "Borrow money" else "Borrow from $name"
                        },
                    )
                },
                navigationIcon = { IconButton(onClick = onClose) { AppIconView(AppIcon.Close, "Close") } },
                actions = {
                    if (settleId != null) {
                        IconButton(onClick = { viewModel.moveToTrash { haptics.perform(Feel.HEAVY); onClose() } }) { AppIconView(AppIcon.Delete, "Move to Trash") }
                    }
                },
            )
        },
    ) { padding ->
        val f = form ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (loan) {
                // A loan started from the + button picks its person here (spec 3.6).
                OutlinedButton(onClick = { pickingPerson = true }, modifier = Modifier.fillMaxWidth()) {
                    AppIconView(AppIcon.People, null, size = 18.dp)
                    Text("  " + name.ifEmpty { "Pick a person" })
                }
            }
            if (name.isNotEmpty()) Text(PersonHistory.headline(name, balance), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(
                    selected = f.direction == DebtDirection.IN,
                    onClick = { viewModel.update { it.copy(direction = DebtDirection.IN) } },
                    label = { Text(if (loan) "Borrow" else "$who paid you") },
                )
                FilterChip(
                    selected = f.direction == DebtDirection.OUT,
                    onClick = { viewModel.update { it.copy(direction = DebtDirection.OUT) } },
                    label = { Text(if (loan) "Lend" else "You paid $who") },
                )
            }
            AmountField(value = f.amountText, onValueChange = { v -> viewModel.update { it.copy(amountText = v) } }, label = "Amount", sums = true)
            val after = Settle.after(balance, f)
            Text(
                "After this: " + PersonHistory.headline(name, after).let { if (after == 0L) "all settled" else it },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionHeading(if (f.direction == DebtDirection.IN) "Into account" else "Paid from")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                accounts.forEach { a ->
                    FilterChip(selected = f.accountId == a.id, onClick = { viewModel.update { it.copy(accountId = a.id) } }, label = { Text(a.name) })
                }
            }
            if (accounts.isEmpty()) Text("Add an account in Settings first.", color = MaterialTheme.colorScheme.error)

            EventPicker(events, f.eventId) { id -> viewModel.update { it.copy(eventId = id) } }

            SectionHeading("When")
            OutlinedButton(onClick = { pickingDate = true }) {
                AppIconView(AppIcon.Calendar, null, size = 18.dp)
                Text("  " + LocalDate.parse(f.date).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
            }
            clash?.let { c -> OpeningDateNote(c, onUse = viewModel::useOpeningDate, onCountFrom = { viewModel.countFromEntryDate() }) }
            AppTextField(
                value = f.note,
                onValueChange = { v -> viewModel.update { it.copy(note = v) } },
                label = if (loan) "What for (optional)" else "Note (optional)",
            )

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Text(
                (if (loan) "Loans" else "Settle ups") + " move money between your account and $who. They never count as spending or income." +
                    if (loan) " When it's paid back, use Settle up." else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryButton(text = "Save", onClick = { viewModel.save(onSaved = savedFeel) }, modifier = Modifier.fillMaxWidth())
            KeyboardSpace()
        }

        if (pickingDate) {
            val state = rememberDatePickerState(
                initialSelectedDateMillis = LocalDate.parse(f.date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            )
            DatePickerDialog(
                onDismissRequest = { pickingDate = false },
                confirmButton = {
                    TextButton(onClick = {
                        state.selectedDateMillis?.let { ms ->
                            val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                            viewModel.update { it.copy(date = day) }
                        }
                        pickingDate = false
                    }) { Text("OK") }
                },
                dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
            ) { DatePicker(state = state) }
        }
    }

    if (pickingPerson) {
        PersonPickerDialog(
            people = people.filter { !it.isArchived },
            onPick = { id -> viewModel.pickPerson(id); pickingPerson = false },
            onNew = { n -> viewModel.addPerson(n); pickingPerson = false },
            onDismiss = { pickingPerson = false },
        )
    }

    warning?.let { w ->
        AlertDialog(
            onDismissRequest = viewModel::dismissWarning,
            title = { Text("More than is owed") },
            text = { Text(w) },
            confirmButton = { TextButton(onClick = { viewModel.save(confirmed = true, onSaved = savedFeel) }) { Text("Save anyway") } },
            dismissButton = { TextButton(onClick = viewModel::dismissWarning) { Text("Change amount") } },
        )
    }
}
