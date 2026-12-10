package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.common.ClockStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.data.SavedEntry
import com.darsh.expensetracker.feature.transactions.domain.History
import com.darsh.expensetracker.feature.transactions.domain.HistoryAction
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** An entry's timeline: Created, Edited, Moved to Trash, Restored, with what changed (spec 2.9). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(viewModel: HistoryViewModel, entryId: String, onBack: () -> Unit, onRestored: (SavedEntry) -> Unit) {
    LaunchedEffect(entryId) { viewModel.show(entryId) }
    val versions by viewModel.versions.collectAsStateWithLifecycle()
    val names by viewModel.names.collectAsStateWithLifecycle()
    var confirm by remember { mutableStateOf<Int?>(null) }
    val timeline = History.timeline(versions) { id -> id?.let { names[it] ?: "(deleted)" } ?: "none" }
    val latest = versions.maxOfOrNull { it.version }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Edit history") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (timeline.isEmpty()) item { Text("No history yet.") }
            itemsIndexed(timeline, key = { _, v -> v.first.version }) { _, (v, changes) ->
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        val label = v.action.label + if (v.snapshot.automatic) " (automatic)" else ""
                        Text("Version ${v.version} · $label", style = MaterialTheme.typography.titleSmall)
                        Text(WHEN.format(Instant.ofEpochMilli(v.at).atZone(ZoneId.systemDefault())),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (v.action == HistoryAction.CREATE) {
                            Text(Money.formatList(v.snapshot.amountPaise), style = MaterialTheme.typography.bodyMedium)
                        }
                        changes.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                        if (v.version != latest && v.action != HistoryAction.DELETE) {
                            TextButton(onClick = { confirm = v.version }) {
                                AppIconView(AppIcon.Restore, null)
                                Text("  Restore this version")
                            }
                        }
                    }
                }
            }
        }
    }

    confirm?.let { version ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Restore version $version?") },
            text = { Text("The entry goes back to how it was then. This is saved as a new edit, so nothing is lost.") },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    viewModel.restoreVersion(entryId, version) { saved -> if (saved != null) onRestored(saved) }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

private val WHEN: DateTimeFormatter get() = ClockStyle.formatter("d MMM yyyy, ")
