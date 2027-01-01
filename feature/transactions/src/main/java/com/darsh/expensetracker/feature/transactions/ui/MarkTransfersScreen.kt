package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.common.SendBack
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.EmptyState
import com.darsh.expensetracker.core.designsystem.Feel
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.designsystem.Spacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Every transfer you've saved, of any month, newest first, each with a switch that marks it to send back (spec 21.2).
 * It makes marking earlier transfers one tap each, without opening and editing them.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkTransfersScreen(viewModel: ListViewModel, onBack: () -> Unit) {
    val all by viewModel.transfersToMark.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    val grey = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Transfers to send back") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        val rows = all ?: return@Scaffold
        if (rows.isEmpty()) {
            EmptyState(AppIcon.Transactions, "No transfers between your accounts yet.", Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize().testTag("mark-transfers"), contentPadding = PaddingValues(Spacing.md)) {
            item {
                Text("Turn on each one you still have to send back.", style = MaterialTheme.typography.bodyMedium, color = grey,
                    modifier = Modifier.padding(bottom = Spacing.sm))
            }
            items(rows, key = { it.id }) { t ->
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = t.marked, role = Role.Switch,
                        onValueChange = { on -> haptics.perform(Feel.TAP); viewModel.markToSendBack(t.id, on) },
                    ).heightIn(min = 64.dp).padding(vertical = Spacing.sm).testTag("mark-${t.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(end = Spacing.md)) {
                        Text("${t.fromName} to ${t.toName}", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            listOfNotNull(Money.formatList(t.amountPaise), SendBack.dayText(LocalDate.parse(t.date).format(DAY), t.planned), t.note).joinToString(" \u00b7 "),
                            style = MaterialTheme.typography.bodySmall, color = grey, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        // Only once part or all of it has gone back: otherwise it repeats the amount above.
                        t.leftPaise?.takeIf { it != t.amountPaise }?.let { left ->
                            Text(if (left > 0) SendBack.rowText(left) else "All sent back", style = MaterialTheme.typography.bodySmall, color = grey)
                        }
                    }
                    Switch(checked = t.marked, onCheckedChange = null)
                }
            }
        }
    }
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy")
