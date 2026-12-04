package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules

/** Expense and income categories with their subcategories (spec 2.2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(
    viewModel: CategoriesViewModel,
    onBack: () -> Unit,
    onAdd: (parentId: String?) -> Unit,
    onEdit: (String) -> Unit,
) {
    val all by viewModel.categories.collectAsStateWithLifecycle()
    val kind by viewModel.kind.collectAsStateWithLifecycle()
    var reordering by remember { mutableStateOf(false) }
    var showArchived by remember { mutableStateOf(false) }

    val groups = CategoryRules.tree(all, kind, forPicker = false)
    val active = groups.filter { !it.category.isArchived }
    val archived = all.filter { it.kind == kind && it.isArchived }

    Scaffold(
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = { Text("Categories") },
                    navigationIcon = { IconButton(onClick = onBack) { AppIconView(AppIcon.Back, "Back") } },
                    actions = { TextButton(onClick = { reordering = !reordering }) { Text(if (reordering) "Done" else "Reorder") } },
                )
                PrimaryTabRow(selectedTabIndex = kind.ordinal) {
                    CategoryKind.entries.forEach { k ->
                        Tab(selected = k == kind, onClick = { viewModel.showKind(k) }, text = { Text(k.label) })
                    }
                }
            }
        },
        floatingActionButton = {
            if (!reordering) FloatingActionButton(onClick = { onAdd(null) }) { AppIconView(AppIcon.Add, "Add category") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            active.forEach { group ->
                val parent = group.category
                item(key = parent.id) {
                    CategoryRow(parent, indent = false, onClick = { onEdit(parent.id) }, trailing = if (reordering) {
                        { MoveButtons { up -> viewModel.move(parent.id, up) } }
                    } else null)
                }
                val subs = group.subcategories.filter { !it.isArchived }
                items(subs, key = { it.id }) { sub ->
                    CategoryRow(sub, indent = true, onClick = { onEdit(sub.id) }, trailing = if (reordering) {
                        { MoveButtons { up -> viewModel.move(sub.id, up) } }
                    } else null)
                }
                if (!reordering) {
                    item(key = "add-${parent.id}") {
                        TextButton(onClick = { onAdd(parent.id) }, modifier = Modifier.padding(start = 40.dp)) {
                            AppIconView(AppIcon.Add, null, size = 18.dp)
                            Text("  Add under ${parent.name}")
                        }
                    }
                }
            }
            if (archived.isNotEmpty() && !reordering) {
                item(key = "archived") {
                    TextButton(onClick = { showArchived = !showArchived }) {
                        Text(if (showArchived) "Hide archived (${archived.size})" else "Show archived (${archived.size})")
                    }
                }
                if (showArchived) {
                    items(archived, key = { "a-" + it.id }) { c ->
                        CategoryRow(c, indent = false, dimmed = true, onClick = { onEdit(c.id) },
                            parentName = all.firstOrNull { it.id == c.parentId }?.name)
                    }
                }
            }
            item { Spacer(Modifier.size(80.dp)) }
        }
    }
}

@Composable
private fun MoveButtons(onMove: (up: Boolean) -> Unit) {
    Row {
        IconButton(onClick = { onMove(true) }) { AppIconView(AppIcon.ArrowUp, "Move up") }
        IconButton(onClick = { onMove(false) }) { AppIconView(AppIcon.ArrowDown, "Move down") }
    }
}

@Composable
private fun CategoryRow(
    c: CategoryItem,
    indent: Boolean,
    onClick: () -> Unit,
    dimmed: Boolean = false,
    parentName: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(start = if (indent) 40.dp else 0.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.xs, horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val size = if (indent) 32.dp else 40.dp
        Box(Modifier.size(size).clip(CircleShape).background(hexColor(c.color)), contentAlignment = Alignment.Center) {
            AppIconView(categoryIcon(c.icon), null, tint = Color.White, size = if (indent) 18.dp else 22.dp)
        }
        Spacer(Modifier.width(Spacing.md))
        Column(Modifier.weight(1f)) {
            Text(
                c.name,
                style = if (indent) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                fontWeight = if (indent) FontWeight.Normal else FontWeight.Medium,
                color = if (dimmed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            if (parentName != null) {
                Text("in $parentName", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}
