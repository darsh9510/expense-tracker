package com.darsh.expensetracker.feature.transactions.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.darsh.expensetracker.core.common.Money
import com.darsh.expensetracker.core.database.dao.AccountWithBalance
import com.darsh.expensetracker.core.database.entity.TransactionEntity
import com.darsh.expensetracker.core.designsystem.KeyboardSpace
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.feature.splits.ui.SplitEditor
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.feature.transactions.data.SavedEntry
import com.darsh.expensetracker.feature.transactions.domain.CategoryItem
import com.darsh.expensetracker.feature.transactions.domain.CategoryRules
import com.darsh.expensetracker.feature.transactions.domain.EntryForm
import com.darsh.expensetracker.feature.transactions.domain.EntryType
import com.darsh.expensetracker.feature.transactions.domain.TagRules
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Add or edit an expense or income (spec 2.4). [entryId] null means a new entry.
 * [onSaved] gets what changed, so the caller can offer Undo.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryScreen(
    viewModel: EntryViewModel,
    entryId: String?,
    onSaved: (SavedEntry) -> Unit,
    onClose: () -> Unit,
    refundOf: String? = null,
    onAddRefund: (expenseId: String) -> Unit = {},
    onOpenHistory: (entryId: String) -> Unit = {},
    onMakeRecurring: ((RecurringStart) -> Unit)? = null,
    /** Opened from a "Remind me" notification: (rule id, date) to fill the entry from (spec 2.7). */
    fromRule: Pair<String, String>? = null,
    /** Shows the Split switch (spec 3.3). Off until v0.3 is released (developer switch). */
    showSplit: Boolean = true,
    /** "Lend or borrow money" for a new entry: loans have their own screen (spec 3.6). */
    onLendOrBorrow: (() -> Unit)? = null,
    /** Paying a card's bill: (card account id, amount) to fill a transfer with (spec 4.3). */
    payCard: Pair<String, Long>? = null,
    /** A new entry filled in from elsewhere, such as a subscription renewal (spec 4.4). */
    prefill: com.darsh.expensetracker.feature.transactions.domain.EntryPrefill? = null,
) {
    LaunchedEffect(entryId, refundOf, fromRule, payCard, prefill) { viewModel.start(entryId, refundOf, fromRule, payCard, prefill) }
    val recentExpenses by viewModel.recentExpenses.collectAsStateWithLifecycle()
    val refundInfo by viewModel.refundInfo.collectAsStateWithLifecycle()
    val loadedId by viewModel.loadedId.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val allTags by viewModel.allTags.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val people by viewModel.people.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    var templateName by remember { mutableStateOf<String?>(null) }
    var templateError by remember { mutableStateOf<String?>(null) }
    var templateSaved by remember { mutableStateOf(false) }

    var askDiscard by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    var pickingTime by remember { mutableStateOf(false) }
    var tagText by remember { mutableStateOf("") }
    val amountFocus = remember { FocusRequester() }

    val ready = loadedId == entryId
    val leave = { if (viewModel.hasChanges) askDiscard = true else onClose() }
    BackHandler(onBack = leave)

    // A new entry opens with the amount box focused, so the number keyboard comes up straight away.
    LaunchedEffect(ready) { if (ready && entryId == null) runCatching { amountFocus.requestFocus() } }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (entryId != null) "Edit entry" else if (refundOf != null) "New refund" else "New entry") },
                navigationIcon = { IconButton(onClick = leave) { AppIconView(AppIcon.Close, "Close") } },
                actions = {
                    if (entryId != null) {
                        IconButton(onClick = { viewModel.moveToTrash(entryId) { saved -> if (saved != null) onSaved(saved) else onClose() } }) { AppIconView(AppIcon.Delete, "Move to Trash") }
                    }
                },
            )
        },
    ) { padding ->
        if (!ready) return@Scaffold
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            // Quick templates for a new entry: tap fills the form, long press saves it for today (spec 2.8).
            if (entryId == null && refundOf == null && templates.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    templates.forEach { t ->
                        TemplateChip(t.name, onTap = { viewModel.useTemplate(t) }, onLongPress = { viewModel.quickAdd(t, onSaved) })
                    }
                }
                Text(
                    "Tap a template to fill the form. Press and hold to add it straight away.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (entryId == null && refundOf == null && onLendOrBorrow != null) {
                TextButton(onClick = onLendOrBorrow) {
                    AppIconView(AppIcon.People, null, size = 18.dp)
                    Text("  Lend or borrow money")
                }
            }

            PrimaryTabRow(selectedTabIndex = form.type.ordinal) {
                EntryType.entries.forEach { t ->
                    Tab(selected = t == form.type, onClick = { viewModel.update { it.withType(t) } }, text = { Text(t.label) })
                }
            }

            AmountField(
                value = form.amountText,
                onValueChange = { v -> viewModel.update { it.copy(amountText = v) } },
                label = "Amount",
                modifier = Modifier.focusRequester(amountFocus),
            )

            if (form.type == EntryType.EXPENSE && (showSplit || form.split != null)) {
                SplitEditor(
                    split = form.split,
                    totalPaise = Money.parse(form.amountText.trim())?.takeIf { it > 0 },
                    people = people,
                    onChange = viewModel::updateSplit,
                    onAddPerson = viewModel::addPerson,
                    events = events,
                )
            }

            val kind = form.type.categoryKind
            if (kind != null) {
                SectionHeading("Category")
                val groups = CategoryRules.tree(categories, kind, forPicker = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    groups.forEach { g ->
                        val c = g.category
                        val selected = form.categoryId == c.id
                        Column(
                            Modifier.width(76.dp).clip(MaterialTheme.shapes.medium)
                                .clickable { viewModel.update { it.withCategory(c.id) } }
                                .padding(vertical = Spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(44.dp).clip(CircleShape)
                                    .background(if (selected) hexColor(c.color) else MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                AppIconView(categoryIcon(c.icon), null, tint = if (selected) Color.White else hexColor(c.color))
                            }
                            Text(
                                c.name, style = MaterialTheme.typography.labelSmall, maxLines = 2, textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
                val subs = groups.firstOrNull { it.category.id == form.categoryId }?.subcategories.orEmpty()
                if (subs.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        subs.forEach { s ->
                            FilterChip(
                                selected = form.subcategoryId == s.id,
                                onClick = { viewModel.update { it.copy(subcategoryId = if (it.subcategoryId == s.id) null else s.id) } },
                                label = { Text(s.name) },
                            )
                        }
                    }
                }
            }

            if (form.type == EntryType.TRANSFER) {
                AccountChips("From", accounts, form.accountId) { id -> viewModel.update { it.copy(accountId = id) } }
                AccountChips("To", accounts.filter { it.id != form.accountId }, form.toAccountId) { id ->
                    viewModel.update { it.copy(toAccountId = id) }
                }
            } else if (form.type == EntryType.REFUND) {
                AccountChips("Back to account", accounts, form.accountId) { id -> viewModel.update { it.copy(accountId = id) } }
                RefundOfPicker(recentExpenses, categories, form.refundOfId, onPick = { viewModel.pickRefundOf(it) })
            } else if (form.split?.paidBy == null) {
                // Someone else paid: no money left your accounts, so there's nothing to pick (spec 3.4).
                AccountChips(if (form.type == EntryType.INCOME) "Into account" else "Paid from", accounts, form.accountId) { id ->
                    viewModel.update { it.copy(accountId = id) }
                }
            }

            SectionHeading("When")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { pickingDate = true }) {
                    AppIconView(AppIcon.Calendar, null, size = 18.dp)
                    Text("  " + LocalDate.parse(form.date).format(DateTimeFormatter.ofPattern("d MMM yyyy")))
                }
                OutlinedButton(onClick = { pickingTime = true }) {
                    AppIconView(AppIcon.Time, null, size = 18.dp)
                    Text("  " + (form.time?.let { LocalTime.parse(it).format(DateTimeFormatter.ofPattern("h:mm a")) } ?: "No time"))
                }
            }
            if (EntryForm.isUpcoming(form.date, EntryViewModel.today())) {
                Text("Upcoming", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            AppTextField(value = form.note, onValueChange = { v -> viewModel.update { it.copy(note = v) } }, label = "Note (optional)")

            // A transfer is just money moving between your accounts: no tags (spec 2.5).
            if (form.type != EntryType.TRANSFER) {
                SectionHeading("Tags")
                if (form.tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        form.tags.forEach { t ->
                            InputChip(
                                selected = false,
                                onClick = { viewModel.update { it.withoutTag(t) } },
                                label = { Text(t) },
                                trailingIcon = { AppIconView(AppIcon.Close, "Remove $t", size = 16.dp) },
                            )
                        }
                    }
                }
                val addTag = { text: String ->
                    // "goa" picks an existing "Goa" rather than making a second tag (spec 2.3).
                    val name = TagRules.existing(text, allTags)?.name ?: text
                    viewModel.update { it.withTag(name) }
                    tagText = ""
                }
                OutlinedTextField(
                    value = tagText,
                    onValueChange = { tagText = it },
                    label = { Text("Add a tag") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { addTag(tagText) }),
                    modifier = Modifier.fillMaxWidth(),
                )
                val suggestions = TagRules.suggestions(tagText, allTags).filter { s -> form.tags.none { TagRules.sameName(it, s.name) } }
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        suggestions.forEach { s -> SuggestionChip(onClick = { addTag(s.name) }, label = { Text(s.name) }) }
                    }
                }
            }

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            PrimaryButton(text = "Save", onClick = { viewModel.save(entryId, onSaved) }, modifier = Modifier.fillMaxWidth())

            if (refundOf == null) {
                TextButton(
                    onClick = { templateError = null; templateSaved = false; templateName = viewModel.suggestedTemplateName() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppIconView(AppIcon.Template, null, size = 18.dp)
                    Text(if (templateSaved) "  Saved as template" else "  Save as template")
                }
            }

            if (onMakeRecurring != null && refundOf == null && fromRule == null && form.type != EntryType.REFUND) {
                TextButton(onClick = { onMakeRecurring(viewModel.recurringStart(savedEntry = entryId != null)) }, modifier = Modifier.fillMaxWidth()) {
                    AppIconView(AppIcon.Repeat, null, size = 18.dp)
                    Text("  Make recurring")
                }
            }

            if (entryId != null) {
                TextButton(onClick = { onOpenHistory(entryId) }, modifier = Modifier.fillMaxWidth()) {
                    AppIconView(AppIcon.History, null, size = 18.dp)
                    Text("  Edit history")
                }
            }

            // On a saved expense: how much came back, and a way to record a refund (spec 2.6).
            refundInfo?.let { (refunded, total) ->
                if (refunded > 0) {
                    Text(
                        "Refunded ${Money.formatList(refunded)} of ${Money.formatList(total)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.money.income,
                    )
                }
                if (entryId != null && refunded < total) {
                    OutlinedButton(onClick = { onAddRefund(entryId) }, modifier = Modifier.fillMaxWidth()) { Text("Add refund") }
                }
            }
            KeyboardSpace()
        }
    }

    templateName?.let { name ->
        AlertDialog(
            onDismissRequest = { templateName = null },
            title = { Text("Save as template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Text("Leave the amount empty if it changes each time, and you'll only type the amount.")
                    OutlinedTextField(
                        value = name,
                        onValueChange = { templateName = it; templateError = null },
                        label = { Text("Name") },
                        singleLine = true,
                        isError = templateError != null,
                        supportingText = templateError?.let { e -> { Text(e) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveAsTemplate(name) { error ->
                        if (error == null) { templateName = null; templateSaved = true } else templateError = error
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { templateName = null }) { Text("Cancel") } },
        )
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text("Discard changes?") },
            text = { Text("What you typed here won't be saved.") },
            confirmButton = { TextButton(onClick = { askDiscard = false; onClose() }) { Text("Discard") } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text("Keep editing") } },
        )
    }

    if (pickingDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.parse(form.date).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        val day = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                        viewModel.update { it.copy(date = day) }
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state) }
    }

    if (pickingTime) {
        val now = form.time?.let(LocalTime::parse) ?: LocalTime.now()
        val state = rememberTimePickerState(initialHour = now.hour, initialMinute = now.minute)
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Time") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.update { it.copy(time = LocalTime.of(state.hour, state.minute).format(EntryViewModel.TIME)) }
                    pickingTime = false
                }) { Text("OK") }
            },
            dismissButton = {
                // Without a time, the entry sorts to the end of its day (spec 2.4).
                TextButton(onClick = { viewModel.update { it.copy(time = null) }; pickingTime = false }) { Text("No time") }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountChips(title: String, accounts: List<AccountWithBalance>, selected: String?, onPick: (String) -> Unit) {
    SectionHeading(title)
    if (accounts.isEmpty()) {
        Text("Add an account first, from Accounts on Home.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        accounts.forEach { a -> FilterChip(selected = selected == a.id, onClick = { onPick(a.id) }, label = { Text(a.name) }) }
    }
}

/** Picks the expense a refund belongs to, or none for cashback on its own (spec 2.6). */
@Composable
private fun RefundOfPicker(
    expenses: List<TransactionEntity>,
    categories: List<CategoryItem>,
    selected: String?,
    onPick: (String?) -> Unit,
) {
    SectionHeading("Refund of")
    val names = categories.associate { it.id to it.name }
    Column {
        PickRow("Nothing: it's cashback or a reward", selected == null) { onPick(null) }
        expenses.take(15).forEach { e ->
            val label = listOfNotNull(names[e.categoryId], e.note).joinToString(" · ").ifEmpty { "Expense" }
            val day = LocalDate.parse(e.date).format(DateTimeFormatter.ofPattern("d MMM"))
            PickRow("$day  $label  ${Money.formatList(e.amountPaise)}", selected == e.id) { onPick(e.id) }
        }
    }
}

@Composable
private fun PickRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A template chip that knows a tap from a long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TemplateChip(name: String, onTap: () -> Unit, onLongPress: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier.clip(MaterialTheme.shapes.small).combinedClickable(
            onClick = onTap,
            onLongClick = { haptics.performHapticFeedback(HapticFeedbackType.LongPress); onLongPress() },
            onLongClickLabel = "Add straight away",
        ),
    ) {
        Text(name, style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}
