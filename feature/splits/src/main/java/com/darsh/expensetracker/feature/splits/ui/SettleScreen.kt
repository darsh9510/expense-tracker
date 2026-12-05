package com.darsh.expensetracker.feature.splits.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
fun SettleScreen(viewModel: SettleViewModel, personId: String?, settleId: String?, onSaved: (String) -> Unit, onClose: () -> Unit) {
    LaunchedEffect(personId, settleId) {
        if (settleId != null) viewModel.startEdit(settleId) else if (personId != null) viewModel.startNew(personId)
    }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val name by viewModel.name.collectAsStateWithLifecycle()
    val balance by viewModel.balance.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val warning by viewModel.warning.collectAsStateWithLifecycle()
    var pickingDate by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (name.isEmpty()) "Settle up" else "Settle up with $name") },
                navigationIcon = { IconButton(onClick = onClose) { AppIconView(AppIcon.Close, "Close") } },
                actions = {
                    if (settleId != null) {
                        IconButton(onClick = { viewModel.moveToTrash(onClose) }) { AppIconView(AppIcon.Delete, "Move to Trash") }
                    }
                },
            )
        },
    ) { padding ->
        val f = form ?: return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(PersonHistory.headline(name, balance), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(selected = f.direction == DebtDirection.IN, onClick = { viewModel.update { it.copy(direction = DebtDirection.IN) } }, label = { Text("$name paid you") })
                FilterChip(selected = f.direction == DebtDirection.OUT, onClick = { viewModel.update { it.copy(direction = DebtDirection.OUT) } }, label = { Text("You paid $name") })
            }
            AmountField(value = f.amountText, onValueChange = { v -> viewModel.update { it.copy(amountText = v) } }, label = "Amount")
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

            SectionHeading("When")
            OutlinedButton(onClick = { pickingDate = true }) {
                AppIconView(AppIcon.Calendar, null, size = 18.dp)
                Text("  " + LocalDate.parse(f.date).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
            }
            AppTextField(value = f.note, onValueChange = { v -> viewModel.update { it.copy(note = v) } }, label = "Note (optional)")

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Text(
                "Settle ups move money between your account and $name. They never count as spending or income.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryButton(text = "Save", onClick = { viewModel.save(onSaved = onSaved) }, modifier = Modifier.fillMaxWidth())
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

    warning?.let { w ->
        AlertDialog(
            onDismissRequest = viewModel::dismissWarning,
            title = { Text("More than is owed") },
            text = { Text(w) },
            confirmButton = { TextButton(onClick = { viewModel.save(confirmed = true, onSaved = onSaved) }) { Text("Save anyway") } },
            dismissButton = { TextButton(onClick = viewModel::dismissWarning) { Text("Change amount") } },
        )
    }
}
