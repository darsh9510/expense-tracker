package com.darsh.expensetracker.feature.transactions.ui

import com.darsh.expensetracker.core.common.ClockStyle
import androidx.activity.compose.BackHandler
import com.darsh.expensetracker.feature.transactions.domain.EntryLayout
import com.darsh.expensetracker.core.database.accounts.DefaultAccount
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import com.darsh.expensetracker.core.designsystem.AppTheme
import com.darsh.expensetracker.core.designsystem.AmountField
import com.darsh.expensetracker.feature.splits.ui.SplitEditor
import com.darsh.expensetracker.core.designsystem.AppIcon
import com.darsh.expensetracker.core.designsystem.AppIconView
import com.darsh.expensetracker.core.designsystem.AppTextField
import com.darsh.expensetracker.core.designsystem.PrimaryButton
import com.darsh.expensetracker.core.designsystem.SectionHeading
import com.darsh.expensetracker.core.designsystem.Spacing
import com.darsh.expensetracker.core.designsystem.WheelTimePicker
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
    val categoryUse by viewModel.categoryUse.collectAsStateWithLifecycle()
    val moreOpen by viewModel.moreOpen.collectAsStateWithLifecycle()
    var showAllCategories by remember { mutableStateOf(false) }
    /** "+ New account" is open: false for the entry's account, true for a transfer's To, null when closed. */
    var newAccountFor by remember { mutableStateOf<Boolean?>(null) }
    val amountFocus = remember { FocusRequester() }

    val ready = loadedId == entryId
    var moreShown by remember(ready) {
        mutableStateOf(EntryLayout.startsOpen(moreOpen, editing = entryId != null, hasSplit = form.split != null, tags = form.tags.size))
    }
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
        // Save stays in sight above the keyboard (spec 9.8).
        bottomBar = {
            if (ready) {
                Surface(tonalElevation = 3.dp) {
                    PrimaryButton(
                        text = "Save",
                        onClick = { viewModel.save(entryId, onSaved) },
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    )
                }
            }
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

            // 1. What kind of entry (spec 9.8). Refunds are added from their expense, so they aren't in this toggle.
            if (form.type != EntryType.REFUND) {
                val kinds = listOf(EntryType.EXPENSE, EntryType.INCOME, EntryType.TRANSFER)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    kinds.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = form.type == t,
                            onClick = { viewModel.update { it.withType(t) } },
                            shape = SegmentedButtonDefaults.itemShape(i, kinds.size),
                            label = { Text(t.label) },
                        )
                    }
                }
            }

            // 2. The amount, large, with the number keyboard up.
            AmountField(
                value = form.amountText,
                onValueChange = { v -> viewModel.update { it.copy(amountText = v) } },
                label = "Amount",
                large = true,
                modifier = Modifier.focusRequester(amountFocus),
            )

            // 3. Category: the most used first, the rest under "All".
            val kind = form.type.categoryKind
            if (kind != null) {
                SectionHeading("Category")
                val uses = categoryUse[form.type].orEmpty()
                val groups = EntryLayout.byUse(CategoryRules.tree(categories, kind, forPicker = true), uses) { it.category.id }
                val shown = if (showAllCategories) groups else EntryLayout.firstFew(groups, form.categoryId) { it.category.id }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    shown.forEach { g ->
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
                                c.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
                if (groups.size > shown.size || showAllCategories) {
                    TextButton(onClick = { showAllCategories = !showAllCategories }) {
                        Text(if (showAllCategories) "Fewer categories" else "All categories (${groups.size})")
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

            // 4. Account, with the default already picked and "+ New account" at the end.
            if (form.type == EntryType.TRANSFER) {
                AccountChips("From", accounts, form.accountId, onNew = { newAccountFor = false }) { id -> viewModel.update { it.copy(accountId = id) } }
                AccountChips("To", accounts.filter { it.id != form.accountId }, form.toAccountId, onNew = { newAccountFor = true }) { id ->
                    viewModel.update { it.copy(toAccountId = id) }
                }
            } else if (form.type == EntryType.REFUND) {
                AccountChips("Back to account", accounts, form.accountId, onNew = { newAccountFor = false }) { id -> viewModel.update { it.copy(accountId = id) } }
                RefundOfPicker(recentExpenses, categories, form.refundOfId, onPick = { viewModel.pickRefundOf(it) })
            } else if (form.split?.paidBy == null) {
                // Someone else paid: no money left your accounts, so there's nothing to pick (spec 3.4).
                AccountChips(if (form.type == EntryType.INCOME) "Into" else "Paid from", accounts, form.accountId, onNew = { newAccountFor = false }) { id ->
                    viewModel.update { it.copy(accountId = id) }
                }
            }

            // 5. Date: today, yesterday or another day.
            SectionHeading("Date")
            val todayDate = LocalDate.parse(EntryViewModel.today())
            val day = LocalDate.parse(form.date)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FilterChip(selected = day == todayDate, onClick = { viewModel.update { it.copy(date = todayDate.toString()) } }, label = { Text("Today") })
                FilterChip(
                    selected = day == todayDate.minusDays(1),
                    onClick = { viewModel.update { it.copy(date = todayDate.minusDays(1).toString()) } },
                    label = { Text("Yesterday") },
                )
                val other = day != todayDate && day != todayDate.minusDays(1)
                FilterChip(
                    selected = other,
                    onClick = { pickingDate = true },
                    label = { Text(if (other) day.format(DateTimeFormatter.ofPattern("d MMM yyyy")) else "Pick a date") },
                    leadingIcon = { AppIconView(AppIcon.Calendar, null, size = 18.dp) },
                )
            }
            if (EntryForm.isUpcoming(form.date, EntryViewModel.today())) {
                Text("Upcoming", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }

            // 6. Note.
            AppTextField(value = form.note, onValueChange = { v -> viewModel.update { it.copy(note = v) } }, label = "Note (optional)")

            message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

            // Everything else, one tap away (spec 9.8). Opens by itself when an entry being edited uses any of it.
            val canSplit = form.type == EntryType.EXPENSE && (showSplit || form.split != null)
            val summary = EntryLayout.moreSummary(splitPeople = form.split?.people?.size, tags = form.tags.size)
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { moreShown = !moreShown; viewModel.setMoreOpen(moreShown) }
                    .padding(vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("More options", style = MaterialTheme.typography.titleMedium)
                    Text(
                        summary ?: "Split, tags, time, template, repeat",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (summary != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AppIconView(if (moreShown) AppIcon.ExpandLess else AppIcon.ExpandMore, if (moreShown) "Hide more options" else "Show more options")
            }

            if (moreShown) {
                if (canSplit) {
                    SplitEditor(
                        split = form.split,
                        totalPaise = Money.parse(form.amountText.trim())?.takeIf { it > 0 },
                        people = people,
                        onChange = viewModel::updateSplit,
                        onAddPerson = viewModel::addPerson,
                        events = events,
                    )
                }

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

                SectionHeading("Time")
                OutlinedButton(onClick = { pickingTime = true }) {
                    AppIconView(AppIcon.Time, null, size = 18.dp)
                    Text("  " + (form.time?.let { ClockStyle.time(LocalTime.parse(it)) } ?: "No time"))
                }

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

                if (entryId == null && refundOf == null && onLendOrBorrow != null) {
                    TextButton(onClick = onLendOrBorrow, modifier = Modifier.fillMaxWidth()) {
                        AppIconView(AppIcon.People, null, size = 18.dp)
                        Text("  Lend or borrow money")
                    }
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

    newAccountFor?.let { asTo ->
        NewAccountDialog(
            onAdd = { name, type, opening, done -> viewModel.addAccount(name, type, opening, asTo, done) },
            onClose = { newAccountFor = null },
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
        var picked by remember { mutableStateOf(now.hour to now.minute) }
        AlertDialog(
            onDismissRequest = { pickingTime = false },
            title = { Text("Time") },
            text = { WheelTimePicker(now.hour, now.minute, onChange = { h, m -> picked = h to m }) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.update { it.copy(time = LocalTime.of(picked.first, picked.second).format(EntryViewModel.TIME)) }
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
private fun AccountChips(title: String, accounts: List<AccountWithBalance>, selected: String?, onNew: () -> Unit, onPick: (String) -> Unit) {
    SectionHeading(title)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        accounts.forEach { a -> FilterChip(selected = selected == a.id, onClick = { onPick(a.id) }, label = { Text(a.name) }) }
        AssistChip(onClick = onNew, label = { Text("New account") }, leadingIcon = { AppIconView(AppIcon.Add, null, size = 18.dp) })
    }
}

/** "+ New account" from inside an entry (spec 9.8): name, type and an optional opening balance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewAccountDialog(onAdd: (name: String, type: DefaultAccount.Type, opening: String, done: (String?) -> Unit) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(DefaultAccount.Type.BANK) }
    var opening by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("New account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AppTextField(value = name, onValueChange = { name = it; error = null }, label = "Name, for example HDFC or Paytm")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    DefaultAccount.Type.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                AmountField(value = opening, onValueChange = { opening = it; error = null }, label = "Money in it now (optional)")
                Text(
                    "Card details such as the statement day can be added later from Accounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { TextButton(onClick = { onAdd(name, type, opening) { e -> if (e == null) onClose() else error = e } }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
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
