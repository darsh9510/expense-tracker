package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.BalanceFix
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.FilterChip
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SecondaryButton
import com.darsh.expensetracker.core.designsystem.Spacing

/**
 * Fix a wrong balance (spec 13.2). With [accountId], type the real balance and Save adds one balance fix.
 * With [entryId], an existing fix opens to change its amount, direction or note, or to go to Trash.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FixBalanceScreen(viewModel: FixBalanceViewModel, accountId: String?, entryId: String?, onDone: () -> Unit) {
    LaunchedEffect(accountId, entryId) {
        if (entryId != null) viewModel.startEdit(entryId) else if (accountId != null) viewModel.startNew(accountId)
    }
    val form by viewModel.form.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    var askBig by remember { mutableStateOf(false) }
    var askTrash by remember { mutableStateOf(false) }
    val editing = entryId != null
    val isCard = account?.type == "CREDIT_CARD"
    val fix = viewModel.fixFor(form, account)
    val save = { haptics.perform(Feel.CONFIRM); viewModel.save(onDone) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (editing) "Balance fix" else "Fix balance") },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            val a = account
            if (a != null) {
                val shown = Money.formatList(BalanceFix.shown(a.balancePaise, isCard))
                Text(
                    if (isCard) "${a.name}: the app says you owe $shown" else "${a.name}: the app says $shown",
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.testTag("fix-app-says"),
                )
            }
            if (editing) {
                AmountField(form.amountText, viewModel::setAmount, label = "Fix amount", modifier = Modifier.fillMaxWidth().testTag("fix-amount"))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    FilterChip(selected = form.direction == "IN", onClick = { viewModel.setDirection("IN") }, label = { Text("Money in") })
                    FilterChip(selected = form.direction == "OUT", onClick = { viewModel.setDirection("OUT") }, label = { Text("Money out") })
                }
                Text(
                    "A balance fix moves the account's balance. It never counts as spending or income.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                AmountField(
                    form.amountText, viewModel::setAmount,
                    label = if (isCard) "What you really owe now" else "Real balance now",
                    modifier = Modifier.fillMaxWidth().testTag("fix-amount"),
                )
                if (form.amountText.isNotBlank()) {
                    Text(
                        BalanceFix.line(fix, isCard),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (fix == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("fix-line"),
                    )
                }
            }
            OutlinedTextField(
                value = form.note, onValueChange = viewModel::setNote, label = { Text("Note") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            PrimaryButton(
                text = "Save",
                enabled = fix != null,
                onClick = { if (fix != null && !editing && BalanceFix.isBig(fix)) askBig = true else save() },
                modifier = Modifier.fillMaxWidth().testTag("fix-save"),
            )
            if (editing) {
                SecondaryButton("Move to Trash", onClick = { askTrash = true }, modifier = Modifier.fillMaxWidth())
            }
        }
    }

    if (askBig) {
        AlertDialog(
            onDismissRequest = { askBig = false },
            title = { Text("That's a big difference") },
            text = { Text("Save a balance fix of ${Money.formatList(fix?.amountPaise ?: 0)} anyway?") },
            confirmButton = { TextButton(onClick = { askBig = false; save() }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { askBig = false }) { Text("Cancel") } },
        )
    }
    if (askTrash) {
        AlertDialog(
            onDismissRequest = { askTrash = false },
            title = { Text("Move to Trash?") },
            text = { Text("The balance goes back to what it was. You can bring it back from Trash.") },
            confirmButton = { TextButton(onClick = { askTrash = false; haptics.perform(Feel.HEAVY); viewModel.moveToTrash(onDone) }) { Text("Move to Trash") } },
            dismissButton = { TextButton(onClick = { askTrash = false }) { Text("Cancel") } },
        )
    }
}
