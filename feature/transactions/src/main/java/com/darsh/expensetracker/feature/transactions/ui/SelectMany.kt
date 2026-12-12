package com.darsh.expensetracker.feature.transactions.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.darsh.expensetracker.core.common.Feel
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.EntrySelection
import com.darsh.expensetracker.core.designsystem.FilterChip
import com.darsh.expensetracker.core.designsystem.IconBubble
import com.darsh.expensetracker.core.designsystem.LocalHaptics
import com.darsh.expensetracker.core.designsystem.SavedGlow
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.data.BulkEditor
import com.darsh.expensetracker.feature.transactions.data.CategoryRepository
import com.darsh.expensetracker.feature.transactions.data.EntryRepository
import com.darsh.expensetracker.feature.transactions.data.TagRepository
import com.darsh.expensetracker.feature.transactions.domain.BulkEdit
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryKind
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules
import com.darsh.expensetracker.feature.transactions.domain.TagItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Changing many entries at once (spec 13.8): the pickers' lists, the changes, and the line that says what happened. */
@HiltViewModel
class SelectManyViewModel @Inject constructor(
    private val editor: BulkEditor,
    entries: EntryRepository,
    categoryRepo: CategoryRepository,
    private val tags: TagRepository,
) : ViewModel() {
    val categories: StateFlow<List<CategoryItem>> =
        categoryRepo.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val accounts: StateFlow<List<AccountWithBalance>> =
        entries.observeAccounts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val allTags: StateFlow<List<TagItem>> =
        tags.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _line = MutableStateFlow<String?>(null)
    /** "Changed 5. 2 transfers left as they were." under the chosen count, or null. */
    val line: StateFlow<String?> = _line.asStateFlow()
    fun clearLine() { _line.value = null }

    private fun change(after: () -> Unit, block: suspend () -> EntryRepository.BulkResult?) = viewModelScope.launch {
        val result = runCatching { block() }.getOrNull()
        if (result == null) {
            _line.value = "Couldn't change them. Nothing was changed."
            return@launch
        }
        result.changed.forEach { SavedGlow.mark(it, null) }
        _line.value = BulkEditor.line(result)
        after()
    }

    fun setCategory(ids: List<String>, categoryId: String, subcategoryId: String?, after: () -> Unit) =
        change(after) { editor.setCategory(ids, categoryId, subcategoryId) }

    fun setAccount(ids: List<String>, accountId: String, after: () -> Unit) = change(after) { editor.setAccount(ids, accountId) }

    fun tag(ids: List<String>, tagId: String, add: Boolean, after: () -> Unit) = change(after) { editor.tag(ids, tagId, add) }

    /** A tag typed in: made if it's new, then added to every chosen entry. */
    fun addNewTag(ids: List<String>, typed: String, after: () -> Unit) = change(after) {
        val id = tags.findOrCreate(typed) ?: return@change null
        editor.tag(ids, id, add = true)
    }

    fun moveToTrash(ids: List<String>, after: () -> Unit) = change(after) { editor.moveToTrash(ids) }
}

private enum class Picker { CATEGORY, ACCOUNT, TAGS, TRASH }

/**
 * The bars shown while choosing many entries (spec 13.8): at the top "3 chosen", Close and Select all; at the
 * bottom Category, Account, Tags and Move to Trash. Drawn over the screen. Each change vibrates once when saved.
 */
@Composable
fun BoxScope.SelectManyBars(viewModel: SelectManyViewModel, selection: EntrySelection) {
    val haptics = LocalHaptics.current
    val line by viewModel.line.collectAsStateWithLifecycle()
    var picker by remember { mutableStateOf<Picker?>(null) }
    val ids = selection.chosen.toList()
    val done: () -> Unit = { haptics.perform(Feel.CONFIRM); picker = null }

    Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 4.dp) {
        Row(Modifier.statusBarsPadding().heightIn(min = 64.dp).padding(horizontal = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.clearLine(); selection.stop() }, modifier = Modifier.testTag("select-close")) {
                AppIconView(AppIcon.Close, "Stop selecting")
            }
            Text(BulkEdit.chosen(ids.size), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).testTag("select-count"))
            if (selection.onScreen.isNotEmpty()) {
                TextButton(onClick = { selection.selectAll() }, modifier = Modifier.testTag("select-all")) { Text("Select all") }
            }
        }
    }

    Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp) {
        Column(Modifier.navigationBarsPadding().padding(Spacing.sm)) {
            line?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs).testTag("select-line"))
            }
            Row(Modifier.fillMaxWidth()) {
                BarButton("Category", AppIcon.Category, ids.isNotEmpty(), "select-category") { viewModel.clearLine(); picker = Picker.CATEGORY }
                BarButton("Account", AppIcon.Bank, ids.isNotEmpty(), "select-account") { viewModel.clearLine(); picker = Picker.ACCOUNT }
                BarButton("Tags", AppIcon.Tag, ids.isNotEmpty(), "select-tags") { viewModel.clearLine(); picker = Picker.TAGS }
                BarButton("Move to Trash", AppIcon.Delete, ids.isNotEmpty(), "select-trash", danger = true) { viewModel.clearLine(); picker = Picker.TRASH }
            }
        }
    }

    when (picker) {
        Picker.CATEGORY -> {
            val categories by viewModel.categories.collectAsStateWithLifecycle()
            BulkCategorySheet(categories, onClose = { picker = null }) { cat, sub -> viewModel.setCategory(ids, cat, sub, done) }
        }
        Picker.ACCOUNT -> {
            val accounts by viewModel.accounts.collectAsStateWithLifecycle()
            BulkSheet("Account", onClose = { picker = null }) {
                Text("For expenses, income and refunds. Transfers, loans and bills someone else paid stay as they are.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                accounts.forEach { a ->
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { viewModel.setAccount(ids, a.id, done) }
                            .heightIn(min = 56.dp).padding(horizontal = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                    ) {
                        IconBubble(accountIcon(a.type), MaterialTheme.colorScheme.primary, size = 36.dp)
                        Text(a.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Picker.TAGS -> {
            val all by viewModel.allTags.collectAsStateWithLifecycle()
            BulkSheet("Tags", onClose = { picker = null }) {
                Text("Add a tag to every chosen entry, or take it off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                all.forEach { t ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        Text("#" + t.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = { viewModel.tag(ids, t.id, add = false, after = done) }) { Text("Take off") }
                        OutlinedButton(onClick = { viewModel.tag(ids, t.id, add = true, after = done) }) { Text("Add") }
                    }
                }
                var typed by remember { mutableStateOf("") }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OutlinedTextField(typed, { typed = it }, placeholder = { Text("New tag") }, singleLine = true, modifier = Modifier.weight(1f).testTag("select-new-tag"))
                    OutlinedButton(onClick = { viewModel.addNewTag(ids, typed, done) }, enabled = typed.isNotBlank()) { Text("Add") }
                }
            }
        }
        Picker.TRASH -> AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(BulkEdit.trashQuestion(ids.size)) },
            text = { Text("You can bring them back from Trash.") },
            confirmButton = {
                TextButton(onClick = {
                    picker = null
                    haptics.perform(Feel.HEAVY)
                    viewModel.moveToTrash(ids) { selection.stop() }
                }, modifier = Modifier.testTag("select-trash-confirm")) { Text("Move to Trash") }
            },
            dismissButton = { TextButton(onClick = { picker = null }) { Text("Cancel") } },
        )
        null -> Unit
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.BarButton(label: String, icon: AppIcon, enabled: Boolean, tag: String, danger: Boolean = false, onClick: () -> Unit) {
    val color = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        danger -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 56.dp).padding(vertical = Spacing.xs).testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIconView(icon, null, tint = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BulkSheet(title: String, onClose: () -> Unit, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
            Spacer(Modifier.height(Spacing.md))
        }
    }
}

/**
 * Spending or income categories, each with its subcategories as chips (spec 13.8). Tapping a category sets it
 * with no subcategory; tapping a chip sets that subcategory.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BulkCategorySheet(categories: List<CategoryItem>, onClose: () -> Unit, onPick: (String, String?) -> Unit) {
    var kind by remember { mutableStateOf(CategoryKind.EXPENSE) }
    BulkSheet("Category", onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            FilterChip(selected = kind == CategoryKind.EXPENSE, onClick = { kind = CategoryKind.EXPENSE }, label = { Text("Spending") })
            FilterChip(selected = kind == CategoryKind.INCOME, onClick = { kind = CategoryKind.INCOME }, label = { Text("Income") })
        }
        Text(
            if (kind == CategoryKind.EXPENSE) "Changes the chosen expenses. Other entries stay as they are."
            else "Changes the chosen income. Other entries stay as they are.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CategoryRules.tree(categories, kind, forPicker = true).forEach { g ->
            val c = g.category
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { onPick(c.id, null) }
                        .heightIn(min = 52.dp).padding(horizontal = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    IconBubble(categoryIcon(c.icon), hexColor(c.color), size = 36.dp)
                    Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (g.subcategories.isNotEmpty()) {
                    FlowRow(Modifier.padding(start = 60.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        g.subcategories.forEach { s ->
                            FilterChip(selected = false, onClick = { onPick(c.id, s.id) }, label = { Text(s.name) })
                        }
                    }
                }
            }
        }
    }
}
