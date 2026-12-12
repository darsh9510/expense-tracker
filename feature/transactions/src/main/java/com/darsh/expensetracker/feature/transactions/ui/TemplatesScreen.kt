package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.testTag
import com.darsh.expensetracker.core.designsystem.LoadingRows
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppCard
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.feature.transactions.domain.TemplateItem
import com.darsh.expensetracker.feature.transactions.domain.WidgetTemplates

/** Settings › Templates: make, change, rename or delete quick templates (specs 2.8, 12.4). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
    viewModel: TemplatesViewModel,
    onBack: () -> Unit,
    onNew: () -> Unit = {},
    onEdit: (String) -> Unit = {},
    onWidgetButtons: () -> Unit = {},
) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val onWidget by viewModel.onWidget.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Pair<TemplateItem, String>?>(null) }
    var renameError by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<TemplateItem?>(null) }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Templates") },
                navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                actions = { IconButton(onClick = onNew, modifier = Modifier.testTag("template-new")) { AppIconView(AppIcon.Add, "New template") } },
            )
        },
    ) { padding ->
        val list = templates ?: run { LoadingRows(Modifier.padding(padding)); return@Scaffold }
        if (list.isEmpty()) {
            Box(Modifier.padding(padding).fillMaxSize().padding(Spacing.lg), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "No templates yet. Tap New template, or on any entry tap \"Save as template\".",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    TextButton(onClick = onNew) { Text("New template") }
                }
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // Choose which templates the home screen widget shows (D-63): opens Settings › Widget › Buttons.
            item(key = "widget") {
                AppCard {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onWidgetButtons).padding(Spacing.md).testTag("templates-widget"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBubble(AppIcon.Home, MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                            Text("Add to widget", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (onWidget.isEmpty()) "Pick templates to show as buttons on your home screen widget"
                                else "${onWidget.size} of ${WidgetTemplates.MAX} on your widget. Tap to change.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AppIconView(AppIcon.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            items(list, key = { it.id }) { t ->
                AppCard {
                    // Tap a template to change what it fills in (spec 12.4). Roomier rows (D-63).
                    Row(
                        Modifier.fillMaxWidth().clickable { onEdit(t.id) }.padding(start = Spacing.md, top = Spacing.md, bottom = Spacing.md, end = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconBubble(AppIcon.Template, MaterialTheme.colorScheme.secondary)
                        Column(Modifier.weight(1f).padding(horizontal = Spacing.md)) {
                            Text(t.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                            Text(
                                listOfNotNull(
                                    t.draft.amountPaise?.let { Money.formatList(it) } ?: "Amount typed each time",
                                    if (t.useCount == 1) "used once" else "used ${t.useCount} times",
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (t.id in onWidget) {
                                Text(
                                    "On widget",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = Spacing.xs),
                                )
                            }
                        }
                        IconButton(onClick = { renameError = null; renaming = t to t.name }) { AppIconView(AppIcon.Edit, "Rename ${t.name}") }
                        IconButton(onClick = { deleting = t }) { AppIconView(AppIcon.Delete, "Delete ${t.name}") }
                    }
                }
            }
        }
    }

    renaming?.let { (t, name) ->
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename template") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { renaming = t to it; renameError = null },
                    singleLine = true,
                    isError = renameError != null,
                    supportingText = renameError?.let { e -> { Text(e) } },
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.rename(t.id, name) { e -> if (e == null) renaming = null else renameError = e } }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${t.name}\"?") },
            text = { Text("Entries you added with it stay.") },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(t.id); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}
