package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.layout.Column
import com.darsh.expensetracker.core.designsystem.LoadingRows
import com.darsh.expensetracker.core.designsystem.EmptyState
import com.darsh.expensetracker.core.common.ClockStyle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.data.TrashItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Settings › Trash: restore entries, or delete them for good (spec 2.11). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(viewModel: HistoryViewModel, onBack: () -> Unit) {
    val trash by viewModel.trash.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<TrashItem?>(null) }
    var confirmForever by remember { mutableStateOf<TrashItem?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Trash") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = { if (!trash.isNullOrEmpty()) TextButton(onClick = { confirmEmpty = true }) { Text("Empty trash") } },
            )
        },
    ) { padding ->
        val items = trash ?: run { LoadingRows(Modifier.padding(padding)); return@Scaffold }
        if (items.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(AppIcon.Delete, "Trash is empty. Deleted entries wait here until you restore them or they are deleted for good.")
            }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            items(items, key = { it.row.id }) { item ->
              Column(Modifier.animateItem()) {
                EntryRowView(item.row, onClick = { picked = item }, hold = false)
                item.deletedAt?.let {
                    // When the clean up removes it (spec 9.4), so nothing disappears by surprise.
                    val goes = item.goesAt?.let { at -> " · Deleted forever on " + GOES.format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())) }.orEmpty()
                    Text(
                        "Deleted " + DELETED.format(Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())) + goes,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 64.dp),
                    )
                }
              }
            }
        }
    }

    picked?.let { item ->
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text("This entry is in Trash") },
            text = { Text("Restore it, or delete it for good.") },
            confirmButton = { TextButton(onClick = { viewModel.restore(item.row.id); picked = null }) { Text("Restore") } },
            dismissButton = {
                TextButton(onClick = { confirmForever = item; picked = null }) {
                    Text("Delete forever", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
    confirmForever?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmForever = null },
            title = { Text("Delete forever?") },
            text = { Text("This can't be undone. Refunds of this expense are deleted with it.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteForever(item.row.id); confirmForever = null }) {
                    Text("Delete forever", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmForever = null }) { Text("Cancel") } },
        )
    }
    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            title = { Text("Empty trash?") },
            text = { Text("Everything in Trash is deleted for good. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.emptyTrash(); confirmEmpty = false }) {
                    Text("Empty trash", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") } },
        )
    }
}

private val DELETED: DateTimeFormatter get() = ClockStyle.formatter("d MMM, ")
private val GOES: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
