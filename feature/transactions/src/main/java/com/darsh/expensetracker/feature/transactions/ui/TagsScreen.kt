package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.TagItem
import com.darsh.expensetracker.feature.transactions.domain.TagRules

/** The Tags screen, opened from Settings (spec 2.3): rename, recolour, mark as 80C, merge, delete. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(viewModel: TagsViewModel, onBack: () -> Unit) {
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<TagItem?>(null) }
    var newName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Tags") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            item {
                // Tags are normally added while writing an entry. This box is handy for setting them up ahead.
                val suggestions = TagRules.suggestions(newName, tags)
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New tag") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        if (newName.isNotBlank()) viewModel.add(newName)
                        newName = ""
                    }),
                    supportingText = {
                        val match = TagRules.existing(newName, tags)
                        when {
                            match != null -> Text("\"${match.name}\" already exists.")
                            suggestions.isNotEmpty() -> Text("Existing: " + suggestions.joinToString { it.name })
                            else -> Text("Press Enter to add.")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (tags.isEmpty()) {
                item { com.darsh.expensetracker.core.designsystem.EmptyState(com.darsh.expensetracker.core.designsystem.AppIcon.Tag, "No tags yet. Tags like \"office\" or \"goa\" group entries across categories.") }
            }
            items(tags, key = { it.id }) { tag ->
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { viewModel.clearMessage(); editing = tag }
                        .padding(vertical = Spacing.sm, horizontal = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(36.dp).clip(CircleShape)
                            .background(tag.color?.let(::hexColor) ?: MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) { AppIconView(AppIcon.Tag, null, size = 20.dp, tint = if (tag.color != null) Color.White else MaterialTheme.colorScheme.onSurfaceVariant) }
                    Spacer(Modifier.width(Spacing.md))
                    Column(Modifier.weight(1f)) {
                        Text(tag.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            (if (tag.entryCount == 1) "1 entry" else "${tag.entryCount} entries") + if (tag.is80C) " · 80C" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AppIconView(AppIcon.ChevronRight, null)
                }
            }
        }
    }

    editing?.let { tag -> TagDialog(viewModel, tag, tags, onClose = { editing = null }) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagDialog(viewModel: TagsViewModel, tag: TagItem, all: List<TagItem>, onClose: () -> Unit) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    var name by remember(tag.id) { mutableStateOf(tag.name) }
    var color by remember(tag.id) { mutableStateOf(tag.color) }
    var is80C by remember(tag.id) { mutableStateOf(tag.is80C) }
    var merging by remember(tag.id) { mutableStateOf(false) }
    var confirmDelete by remember(tag.id) { mutableStateOf(false) }

    when {
        merging -> AlertDialog(
            onDismissRequest = { merging = false },
            title = { Text("Merge \"${tag.name}\" into") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Its entries move to the tag you pick, and \"${tag.name}\" is removed.", style = MaterialTheme.typography.bodyMedium)
                    all.filter { it.id != tag.id }.forEach { other ->
                        TextButton(onClick = { viewModel.merge(tag.id, other.id); onClose() }) { Text(other.name) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { merging = false }) { Text("Cancel") } },
        )
        confirmDelete -> AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${tag.name}\"?") },
            text = { Text("The tag comes off its entries. The entries themselves stay.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(tag.id); onClose() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
        else -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text("Edit tag") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    Text("Colour", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        (listOf<String?>(null) + categoryColors).forEach { hex ->
                            val selected = color == hex
                            Box(
                                Modifier.size(32.dp).clip(CircleShape)
                                    .background(hex?.let(::hexColor) ?: MaterialTheme.colorScheme.surfaceVariant)
                                    .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable { color = hex },
                                contentAlignment = Alignment.Center,
                            ) { if (selected) AppIconView(AppIcon.Check, "Selected", size = 16.dp, tint = if (hex != null) Color.White else MaterialTheme.colorScheme.onSurface) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Counts for 80C", style = MaterialTheme.typography.bodyLarge)
                            Text("Used by the tax helper later on.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = is80C, onCheckedChange = { is80C = it })
                    }
                    message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Row {
                        if (all.size > 1) TextButton(onClick = { merging = true }) { Text("Merge into...") }
                        TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.update(tag.id, name, color, is80C, onClose) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
        )
    }
}
