package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules
import com.darsh.expensetracker.feature.transactions.domain.StarterCategories

/**
 * Add or edit a category (spec 2.2). [categoryId] null means a new one;
 * then [parentId] says which category it goes under, or null for a top-level category.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryEditScreen(viewModel: CategoriesViewModel, categoryId: String?, parentId: String?, onDone: () -> Unit) {
    val all by viewModel.categories.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val saved = all.firstOrNull { it.id == categoryId }
    var choosingParent by remember { mutableStateOf(false) }

    // Wait until the list has loaded, so editing fills in the saved values.
    LaunchedEffect(categoryId, parentId, all.isNotEmpty()) {
        if (categoryId == null) viewModel.startNew(parentId) else if (saved != null) viewModel.startEdit(categoryId)
    }
    val parent = all.firstOrNull { it.id == form.parentId }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        when {
                            categoryId != null -> "Edit category"
                            parent != null -> "New in ${parent.name}"
                            else -> "New ${form.kind.label.lowercase()} category"
                        },
                    )
                },
                navigationIcon = { IconButton(onClick = onDone) { AppIconView(AppIcon.Back, "Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppTextField(value = form.name, onValueChange = { v -> viewModel.update { it.copy(name = v) } }, label = "Name")

            SectionHeading("Icon")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                categoryIcons.forEach { icon ->
                    val selected = categoryIcon(form.icon) == icon
                    Box(
                        Modifier.size(48.dp).clip(CircleShape)
                            .background(if (selected) hexColor(form.color) else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { viewModel.update { it.copy(icon = icon.name) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIconView(icon, icon.name, tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            SectionHeading("Colour")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                categoryColors.forEach { hex ->
                    val selected = form.color == hex
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(hexColor(hex))
                            .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { viewModel.update { it.copy(color = hex) } },
                        contentAlignment = Alignment.Center,
                    ) { if (selected) AppIconView(AppIcon.Check, "Selected", tint = Color.White, size = 20.dp) }
                }
            }

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

            PrimaryButton(text = "Save", onClick = { viewModel.save(categoryId, onSaved = onDone) }, modifier = Modifier.fillMaxWidth())

            if (categoryId != null && saved != null) {
                val targets = CategoryRules.moveTargets(saved, all)
                if (targets.isNotEmpty()) {
                    OutlinedButton(onClick = { choosingParent = true }, modifier = Modifier.fillMaxWidth()) {
                        AppIconView(AppIcon.Subcategory, null)
                        Text("  Move to another category")
                    }
                }
                OutlinedButton(onClick = { viewModel.setArchived(categoryId, !saved.isArchived); onDone() }, modifier = Modifier.fillMaxWidth()) {
                    AppIconView(if (saved.isArchived) AppIcon.Unarchive else AppIcon.Archive, null)
                    Text(if (saved.isArchived) "  Restore from archive" else "  Archive (hide from pickers)")
                }
                when {
                    categoryId in StarterCategories.PROTECTED_IDS -> Hint("This one can be renamed but not deleted, because income tracking uses it.")
                    CategoryRules.canDelete(saved, all) -> TextButton(onClick = { viewModel.delete(categoryId, onDone) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Delete category", color = MaterialTheme.colorScheme.error)
                    }
                    saved.entryCount > 0 -> Hint("This category has ${saved.entryCount} entries, so it can be archived but not deleted.")
                    else -> Hint("Move or delete its subcategories first to delete it.")
                }
            }
        }
    }

    if (choosingParent && saved != null) {
        AlertDialog(
            onDismissRequest = { choosingParent = false },
            title = { Text("Move \"${saved.name}\" to") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    CategoryRules.moveTargets(saved, all).forEach { target ->
                        TextButton(onClick = { choosingParent = false; viewModel.moveTo(saved.id, target.id, onDone) }) {
                            AppIconView(categoryIcon(target.icon), null)
                            Text("  ${target.name}")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosingParent = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
