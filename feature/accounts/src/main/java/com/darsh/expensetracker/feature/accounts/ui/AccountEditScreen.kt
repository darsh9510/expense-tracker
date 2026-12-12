package com.darsh.expensetracker.feature.accounts.ui

import androidx.compose.foundation.background
import com.darsh.expensetracker.core.common.OpeningDates
import com.darsh.expensetracker.core.common.Money
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.accounts.domain.AccountColors
import com.darsh.expensetracker.feature.accounts.domain.AccountType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Add or edit an account (spec 2.1). [accountId] null means a new account. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountEditScreen(
    viewModel: AccountsViewModel,
    accountId: String?,
    onDone: () -> Unit,
    /** Opens an entry from the "before the opening date" list (spec 10.1). */
    onOpenEntry: (String) -> Unit = {},
    /** The card's statement and due days (spec 4.2). Hidden until v0.4 is released. */
    showCardBill: Boolean = true,
) {
    LaunchedEffect(accountId) { if (accountId == null) viewModel.startNew() else viewModel.startEdit(accountId) }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val saved = accounts.firstOrNull { it.id == accountId }
    var pickingDate by remember { mutableStateOf(false) }
    val early by viewModel.early.collectAsStateWithLifecycle()
    val savedOpening by viewModel.savedOpening.collectAsStateWithLifecycle()
    var showEarly by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (accountId == null) "New account" else "Edit account") },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(value = form.name, onValueChange = { v -> viewModel.update { it.copy(name = v) } }, label = "Name")

            SectionHeading("Type")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AccountType.entries.forEach { type ->
                    FilterChip(
                        selected = form.type == type,
                        onClick = {
                            viewModel.update {
                                // Follow the new type's icon unless a different one was picked by hand.
                                val keepIcon = it.icon != it.type.defaultIcon().name
                                it.copy(type = type, icon = if (keepIcon) it.icon else type.defaultIcon().name)
                            }
                        },
                        label = { Text(type.label) },
                    )
                }
            }

            SectionHeading("Icon")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                accountIcons.forEach { icon ->
                    val selected = iconFromName(form.icon, form.type) == icon
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(if (selected) colorFromHex(form.color) else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { viewModel.update { it.copy(icon = icon.name) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIconView(icon, icon.name, tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            SectionHeading("Colour")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AccountColors.presets.forEach { hex ->
                    val selected = form.color == hex
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(colorFromHex(hex))
                            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { viewModel.update { it.copy(color = hex) } },
                        contentAlignment = Alignment.Center,
                    ) { if (selected) AppIconView(AppIcon.Check, "Selected", tint = Color.White, size = 20.dp) }
                }
            }

            SectionHeading("Opening balance")
            AmountField(
                value = form.openingBalanceText,
                onValueChange = { v -> viewModel.update { it.copy(openingBalanceText = v) } },
                label = if (form.type == AccountType.CREDIT_CARD) "Amount owed on the card" else "Balance when you start tracking",
            )
            OutlinedButton(onClick = { pickingDate = true }, modifier = Modifier.fillMaxWidth()) {
                Text("As on " + LocalDate.parse(form.openingDate).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
            }

            // Entries dated before the opening date don't count in the balance (spec 10.1).
            if (accountId != null && early.isNotEmpty()) {
                if (form.openingDate != savedOpening) {
                    OpeningDates.beforeText(early.size)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.testTag("opening-before-count"))
                    }
                } else {
                    val earliest = LocalDate.parse(early.first().date)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)).padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { showEarly = !showEarly }.testTag("opening-early-row"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(OpeningDates.listTitle(early.size), style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.weight(1f))
                            AppIconView(if (showEarly) AppIcon.ExpandLess else AppIcon.ExpandMore, if (showEarly) "Hide them" else "Show them")
                        }
                        Text("They don't count in this account's balance or safe to spend.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (showEarly) early.forEach { e ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { onOpenEntry(e.id) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(OpeningDates.short(LocalDate.parse(e.date)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(64.dp))
                                Text(e.note ?: e.categoryName ?: e.type.lowercase().replaceFirstChar { it.uppercase() },
                                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1)
                                Text(Money.formatList(e.amountPaise), style = MaterialTheme.typography.titleSmall)
                            }
                        }
                        OutlinedButton(onClick = { viewModel.countFromEarliest() }, modifier = Modifier.testTag("opening-count-from")) {
                            Text("Count them from " + OpeningDates.short(earliest), color = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }

            if (form.type == AccountType.CREDIT_CARD && showCardBill) {
                SectionHeading("Card bill")
                Text(
                    "Fill these in to see your billed and unbilled amounts. Leave both days empty to skip.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AppTextField(
                        value = form.statementDayText,
                        onValueChange = { v -> viewModel.update { it.copy(statementDayText = v.filter(Char::isDigit).take(2)) } },
                        label = "Statement day",
                        modifier = Modifier.weight(1f),
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    )
                    AppTextField(
                        value = form.dueDayText,
                        onValueChange = { v -> viewModel.update { it.copy(dueDayText = v.filter(Char::isDigit).take(2)) } },
                        label = "Due day",
                        modifier = Modifier.weight(1f),
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
                    )
                }
                AmountField(
                    value = form.limitText,
                    onValueChange = { v -> viewModel.update { it.copy(limitText = v) } },
                    label = "Credit limit (optional)",
                )
            }

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

            PrimaryButton(text = "Save", onClick = { viewModel.save(onSaved = onDone) }, modifier = Modifier.fillMaxWidth())

            if (accountId != null && saved != null) {
                OutlinedButton(onClick = { viewModel.setArchived(accountId, !saved.isArchived); onDone() }, modifier = Modifier.fillMaxWidth()) {
                    AppIconView(if (saved.isArchived) AppIcon.Unarchive else AppIcon.Archive, null)
                    Text(if (saved.isArchived) "  Restore from archive" else "  Archive")
                }
                if (saved.entryCount == 0) {
                    TextButton(onClick = { viewModel.delete(accountId, onDone) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete account", color = MaterialTheme.colorScheme.error)
                    }
                } else {
                    Text(
                        "This account has ${saved.entryCount} entries, so it can be archived but not deleted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(form.openingDate).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        viewModel.update { it.copy(openingDate = day) }
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }
}
